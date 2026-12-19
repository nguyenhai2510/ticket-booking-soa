package com.ticketbooking.booking_service.controller;

import com.ticketbooking.booking_service.client.EventServiceClient;
import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.client.dto.EventDetailDto;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/bookings/admin/reports")
public class AdminReportController {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final UserServiceClient users;
    private final EventServiceClient events;
    private final NamedParameterJdbcTemplate db;
    public AdminReportController(UserServiceClient users, EventServiceClient events, JdbcTemplate db) {
        this.users = users; this.events = events; this.db = new NamedParameterJdbcTemplate(db);
    }
    private void authorize(String auth) {
        if (auth == null || auth.isBlank()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var user = users.currentUser(auth);
        if (user == null || user.getId() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (!"ADMIN".equals(user.getRole())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }
    public record CategoryRow(UUID id, String name, long total, long available, long held) {}
    public record EventRow(UUID id, String title, long total, long available, long held, long paidOrders,
                           BigDecimal revenue, long issuedTickets, long customers, List<CategoryRow> categories) {}
    public record Report(String dataset, LocalDate from, LocalDate to, UUID eventId, Instant generatedAt,
                         Map<String,Object> summary, Map<String,Object> unresolved,
                         Map<String,Object> unclassified, List<EventRow> events) {}

    @GetMapping
    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public ResponseEntity<Report> report(@RequestHeader(value="Authorization", required=false) String auth,
            @RequestParam(defaultValue="REAL") String dataset, @RequestParam(required=false) UUID eventId,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to) {
        authorize(auth);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(build(auth,dataset,eventId,from,to));
    }
    @GetMapping(value="/csv", produces="text/csv;charset=UTF-8")
    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public ResponseEntity<byte[]> csv(@RequestHeader(value="Authorization", required=false) String auth,
            @RequestParam(defaultValue="REAL") String dataset, @RequestParam(required=false) UUID eventId,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to) {
        authorize(auth);
        Report report = build(auth,dataset,eventId,from,to);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=eventpass-report.csv")
            .contentType(new MediaType("text","csv",StandardCharsets.UTF_8))
            .body(toCsv(report).getBytes(StandardCharsets.UTF_8));
    }
    private Report build(String auth, String dataset, UUID eventId, LocalDate from, LocalDate to) {
        if (!Set.of("REAL","DEMO","ACCEPTANCE").contains(dataset) || (from != null && to != null && from.isAfter(to)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid report filters");
        if ((from != null && (from.getYear() < 1900 || from.getYear() > 9998)) || (to != null && (to.getYear() < 1900 || to.getYear() > 9998)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid date");
        var p = new MapSqlParameterSource().addValue("dataset",dataset).addValue("event",eventId == null ? "" : eventId.toString())
            .addValue("start",Timestamp.from((from == null ? LocalDate.of(1900,1,1) : from).atStartOfDay(ZONE).toInstant()))
            .addValue("end",Timestamp.from((to == null ? LocalDate.of(9999,1,1) : to.plusDays(1)).atStartOfDay(ZONE).toInstant()));
        String paid = """
            WITH paid AS (SELECT b.id,b.event_id,b.user_id,b.total_amount,
                  (SELECT MIN(p.transaction_time) FROM sepay_transactions p WHERE p.booking_id=b.id AND p.transfer_type='in' AND p.outcome='MATCHED') AS paid_at
                FROM bookings b WHERE b.dataset=:dataset AND b.status='CONFIRMED' AND (:event='' OR CAST(b.event_id AS text)=:event)),
            selected AS (SELECT * FROM paid WHERE paid_at>=:start AND paid_at<:end)
            """;
        String metrics = "COUNT(*) AS paid_orders, COALESCE(SUM(s.total_amount),0) AS revenue, COUNT(DISTINCT s.user_id) AS customers, COALESCE(SUM((SELECT count(*) FROM issued_tickets t WHERE t.booking_id=s.id)),0) AS issued_tickets";
        Map<String,Object> summary = db.queryForMap(paid + "SELECT " + metrics + " FROM selected s",p);
        var byEvent = db.queryForList(paid + "SELECT s.event_id," + metrics + " FROM selected s GROUP BY s.event_id",p);
        var bookingMetrics = db.queryForMap("""
            SELECT COUNT(*) AS orders FROM bookings b WHERE b.dataset=:dataset
            AND (:event='' OR CAST(b.event_id AS text)=:event) AND b.booking_time>=:start AND b.booking_time<:end
            """,p);
        summary.putAll(bookingMetrics);
        var held = db.queryForList("""
            SELECT b.event_id, i.ticket_category_id, COALESCE(SUM(i.quantity),0) AS held FROM bookings b JOIN booking_items i ON i.booking_id=b.id
            WHERE b.dataset=:dataset AND b.status='RESERVED' AND b.reserved_until>CURRENT_TIMESTAMP
            AND (:event='' OR CAST(b.event_id AS text)=:event) GROUP BY b.event_id,i.ticket_category_id
            """,p);
        String unresolvedSql = """
            SELECT COUNT(*) AS count, COALESCE(SUM(p.transfer_amount),0) AS amount FROM sepay_transactions p
            LEFT JOIN bookings b ON b.id=p.booking_id
            WHERE p.transfer_type='in' AND p.outcome IN ('PENDING','PENDING_ADMIN','REVIEW')
            AND p.transaction_time>=:start AND p.transaction_time<:end AND
            """;
        Map<String,Object> unresolved = db.queryForMap(unresolvedSql + "b.dataset=:dataset AND (:event='' OR CAST(b.event_id AS text)=:event)",p);
        Map<String,Object> unclassified = db.queryForMap(unresolvedSql + "b.id IS NULL",p);
        List<EventDetailDto> source = events.getAdminEvents(auth);
        if (source == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Event inventory unavailable");
        List<EventRow> rows = new ArrayList<>();
        for (var e : source) {
            if (!dataset.equals(e.getDataset()) || (eventId != null && !eventId.equals(e.getId()))) continue;
            var m = byEvent.stream().filter(x -> e.getId().equals(x.get("event_id"))).findFirst().orElse(Map.of());
            long h = held.stream().filter(x -> e.getId().equals(x.get("event_id"))).mapToLong(x -> ((Number)x.get("held")).longValue()).sum();
            long total=0, available=0;
            List<CategoryRow> categories = new ArrayList<>();
            if (e.getTicketCategories()!=null) for (var c:e.getTicketCategories()) {
                long ct = c.getTotalQuantity()==null?0:c.getTotalQuantity();
                long ca = c.getAvailableQuantity()==null?0:c.getAvailableQuantity();
                long ch = held.stream().filter(x -> e.getId().equals(x.get("event_id")) && c.getId().equals(x.get("ticket_category_id"))).mapToLong(x -> ((Number)x.get("held")).longValue()).sum();
                total += ct; available += ca;
                categories.add(new CategoryRow(c.getId(),c.getName(),ct,ca,ch));
            }
            rows.add(new EventRow(e.getId(),e.getTitle(),total,available,h,num(m,"paid_orders"),
                (BigDecimal)m.getOrDefault("revenue",BigDecimal.ZERO),num(m,"issued_tickets"),num(m,"customers"),categories));
        }
        rows.sort(Comparator.comparing(EventRow::revenue).reversed().thenComparing(x -> x.id().toString()));
        return new Report(dataset,from,to,eventId,Instant.now(),summary,unresolved,unclassified,rows);
    }
    private static long num(Map<String,Object> m,String key) { return ((Number)m.getOrDefault(key,0L)).longValue(); }
    private static String cell(Object value) {
        String s = value == null ? "" : value.toString();
        String stripped = s.stripLeading();
        if (!stripped.isEmpty() && "=+-@".indexOf(stripped.charAt(0)) >= 0) s="'"+s;
        return "\""+s.replace("\"","\"\"")+"\"";
    }
    private static String toCsv(Report r) {
        StringBuilder out=new StringBuilder("\uFEFFsection,event_id,event_name,paid_orders,revenue,customers,issued_tickets,total_capacity,available,held,created_orders\r\n");
        out.append("filters,").append(cell(r.dataset())).append(',').append(cell("from=" + r.from() + ";to=" + r.to() + ";event=" + r.eventId() + ";generated=" + r.generatedAt())).append(",,,,,,,,\r\n");
        out.append("summary,,,").append(r.summary().get("paid_orders")).append(',').append(r.summary().get("revenue")).append(',')
            .append(r.summary().get("customers")).append(',').append(r.summary().get("issued_tickets")).append(",,,,").append(r.summary().get("orders")).append("\r\n");
        for (var e:r.events()) {
            out.append("event,").append(cell(e.id())).append(',').append(cell(e.title())).append(',')
            .append(e.paidOrders()).append(',').append(e.revenue()).append(',').append(e.customers()).append(',').append(e.issuedTickets())
            .append(',').append(e.total()).append(',').append(e.available()).append(',').append(e.held()).append(",\r\n");
            for (var c:e.categories()) out.append("category,").append(cell(e.id())).append(',').append(cell(c.name())).append(",,,,,")
                .append(c.total()).append(',').append(c.available()).append(',').append(c.held()).append(",\r\n");
        }
        out.append("unresolved,,,").append(r.unresolved().get("count")).append(',').append(r.unresolved().get("amount")).append(",,,,,,\r\n");
        out.append("unclassified,,,").append(r.unclassified().get("count")).append(',').append(r.unclassified().get("amount")).append(",,,,,,\r\n");
        return out.toString();
    }
}
