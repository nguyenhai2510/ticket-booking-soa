package com.ticketbooking.booking_service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.ticketbooking.booking_service.client.EventServiceClient;
import com.ticketbooking.booking_service.client.UserServiceClient;
import com.ticketbooking.booking_service.client.dto.EventDetailDto;
import com.ticketbooking.booking_service.client.dto.TicketCategoryDto;
import com.ticketbooking.booking_service.client.dto.UserDto;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = {"eureka.client.enabled=false", "eventpass.event-change.interval-ms=3600000"})
class AdminReportIntegrationTests {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate db;
    @MockitoBean UserServiceClient users;
    @MockitoBean EventServiceClient events;
    @MockitoBean org.springframework.mail.javamail.JavaMailSender sender;
    MockMvc mvc;
    UUID event=UUID.randomUUID(), demoEvent=UUID.randomUUID(), user=UUID.randomUUID(), admin=UUID.randomUUID(), category=UUID.randomUUID();
    UUID paid=UUID.randomUUID(), reserved=UUID.randomUUID(), demo=UUID.randomUUID(), item=UUID.randomUUID(), paidItem=UUID.randomUUID(), paidItem2=UUID.randomUUID();
    long provider=Math.abs(UUID.randomUUID().getMostSignificantBits()%1000000000L)+5000000000L;
    @BeforeEach void setup() {
        mvc=MockMvcBuilders.webAppContextSetup(context).build();
        UserDto a=new UserDto(); a.setId(admin); a.setRole("ADMIN");
        UserDto u=new UserDto(); u.setId(user); u.setRole("USER");
        when(users.currentUser("Bearer admin")).thenReturn(a); when(users.currentUser("Bearer user")).thenReturn(u);
        EventDetailDto real=new EventDetailDto(); real.setId(event); real.setDataset("REAL"); real.setTitle("=SUM(1,2)");
        TicketCategoryDto cat=new TicketCategoryDto(); cat.setId(category); cat.setName("Vé thường"); cat.setTotalQuantity(100); cat.setAvailableQuantity(96); real.setTicketCategories(List.of(cat));
        EventDetailDto d=new EventDetailDto(); d.setId(demoEvent); d.setDataset("DEMO"); d.setTitle("Demo");
        when(events.getAdminEvents("Bearer admin")).thenReturn(List.of(real,d));
        db.update("INSERT INTO bookings(id,user_id,event_id,dataset,total_amount,status,booking_time) VALUES (?,?,?,'REAL',350000,'CONFIRMED','2031-01-02 03:00:00+00')",paid,user,event);
        db.update("INSERT INTO booking_items(id,booking_id,ticket_category_id,quantity,price) VALUES (?,?,?,2,100000),(?,?,?,1,150000)",paidItem,paid,category,paidItem2,paid,UUID.randomUUID());
        for (int ordinal=1; ordinal<=2; ordinal++) db.update("INSERT INTO issued_tickets(id,booking_id,booking_item_id,ticket_category_id,ordinal,qr_secret) VALUES (?,?,?,?,?,?)",UUID.randomUUID(),paid,paidItem,category,ordinal,UUID.randomUUID().toString());
        UUID secondCategory = db.queryForObject("SELECT ticket_category_id FROM booking_items WHERE id=?",UUID.class,paidItem2);
        db.update("INSERT INTO issued_tickets(id,booking_id,booking_item_id,ticket_category_id,ordinal,qr_secret) VALUES (?,?,?,?,1,?)",UUID.randomUUID(),paid,paidItem2,secondCategory,UUID.randomUUID().toString());
        db.update("INSERT INTO bookings(id,user_id,event_id,dataset,total_amount,status,booking_time,reserved_until) VALUES (?,?,?,'REAL',100,'RESERVED','2031-01-02 03:00:00+00',CURRENT_TIMESTAMP + INTERVAL '1 hour')",reserved,user,event);
        db.update("INSERT INTO booking_items(id,booking_id,ticket_category_id,quantity,price) VALUES (?,?,?,2,50)",item,reserved,category);
        db.update("INSERT INTO bookings(id,user_id,event_id,dataset,total_amount,status,booking_time) VALUES (?,?,?,'DEMO',999,'CONFIRMED','2031-01-02 03:00:00+00')",demo,user,demoEvent);
        db.update("INSERT INTO sepay_transactions(provider_id,booking_id,transfer_amount,transfer_type,transaction_time,outcome) VALUES (?,?,350000,'in','2031-01-02 03:00:00+00','MATCHED'),(?,?,350000,'in','2031-01-02 04:00:00+00','MATCHED'),(?,?,999,'in','2031-01-02 03:00:00+00','MATCHED'),(?,?,20,'in','2031-01-02 03:00:00+00','REVIEW'),(?,NULL,30,'in','2031-01-02 03:00:00+00','REVIEW')",provider,paid,provider+1,paid,provider+2,demo,provider+3,paid,provider+4);
    }
    @AfterEach void cleanup() {
        db.update("DELETE FROM sepay_transactions WHERE provider_id BETWEEN ? AND ?",provider,provider+4);
        db.update("DELETE FROM issued_tickets WHERE booking_id IN (?,?,?)",paid,reserved,demo);
        db.update("DELETE FROM booking_items WHERE booking_id IN (?,?,?)",paid,reserved,demo);
        db.update("DELETE FROM bookings WHERE id IN (?,?,?)",paid,reserved,demo);
    }
    @Test void reportAndCsvEnforcePermissionsFiltersAndAgree() throws Exception {
        String path="/api/bookings/admin/reports";
        for (String suffix: List.of("", "/csv")) {
            mvc.perform(get(path+suffix)).andExpect(status().isUnauthorized());
            mvc.perform(get(path+suffix).header("Authorization","Bearer user")).andExpect(status().isForbidden());
            mvc.perform(get(path+suffix).header("Authorization","Bearer admin").param("dataset","BAD")).andExpect(status().isBadRequest());
            mvc.perform(get(path+suffix).header("Authorization","Bearer admin").param("from","2031-01-03").param("to","2031-01-02")).andExpect(status().isBadRequest());
        }
        mvc.perform(get(path).header("Authorization","Bearer admin").param("eventId",event.toString()).param("from","2031-01-02").param("to","2031-01-02"))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control",org.hamcrest.Matchers.containsString("no-store")))
            .andExpect(jsonPath("$.summary.revenue").value(350000)).andExpect(jsonPath("$.summary.paid_orders").value(1))
            .andExpect(jsonPath("$.summary.orders").value(2)).andExpect(jsonPath("$.events[0].held").value(2))
            .andExpect(jsonPath("$.summary.issued_tickets").value(3))
            .andExpect(jsonPath("$.events[0].categories[0].held").value(2))
            .andExpect(jsonPath("$.events[0].available").value(96)).andExpect(jsonPath("$.unresolved.amount").value(20))
            .andExpect(jsonPath("$.unclassified.amount").value(30));
        String csv=mvc.perform(get(path+"/csv").header("Authorization","Bearer admin").param("eventId",event.toString()).param("from","2031-01-02").param("to","2031-01-02"))
            .andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("text/csv"))
            .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(csv.contains("summary,,,1,350000.00,1,3,,,,2"),csv);
        assertTrue(csv.contains("\"'=SUM(1,2)\""),csv);
        assertTrue(csv.contains("\"Vé thường\",,,,,100,96,2,"),csv);
        assertTrue(csv.contains("unresolved,,,1,20.00"),csv); assertTrue(csv.contains("unclassified,,,1,30.00"),csv);
        mvc.perform(get(path).header("Authorization","Bearer admin").param("dataset","DEMO").param("from","2031-01-02").param("to","2031-01-02"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.summary.revenue").value(999)).andExpect(jsonPath("$.events.length()").value(1));
        mvc.perform(get(path).header("Authorization","Bearer admin").param("eventId",event.toString()).param("from","2031-01-03").param("to","2031-01-03"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.summary.paid_orders").value(0)).andExpect(jsonPath("$.summary.revenue").value(0));
    }
}
