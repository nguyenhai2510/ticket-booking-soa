package com.ticketbooking.event_service.entity;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "events")
@Data
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "ticketCategories")
@EqualsAndHashCode(exclude = "ticketCategories")
public class Event {

	/** Derived on every response so that expiry and returned stock need no scheduler. */
	@com.fasterxml.jackson.annotation.JsonProperty(
			access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
	public String getLifecycleStatus() {
		return lifecycleStatus(Instant.now());
	}

	public String lifecycleStatus(Instant now) {
		if ("DRAFT".equals(publicationStatus))
			return "DRAFT";
		if ("CANCELLED".equals(publicationStatus))
			return "CANCELLED";
		if (eventEndAt != null && !now.isBefore(eventEndAt.atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant()))
			return "COMPLETED";
		if (eventDate != null && !now.isBefore(eventDate.atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant()))
			return "CLOSED";
		if (salesStartAt == null || now.isBefore(salesStartAt))
			return "UPCOMING";
		if (salesEndAt == null || !now.isBefore(salesEndAt)) {
			return "CLOSED";
		}
		if (ticketCategories == null || ticketCategories.stream()
			.noneMatch(c -> c.getAvailableQuantity() != null && c.getAvailableQuantity() > 0))
			return "SOLD_OUT";
		return "ON_SALE";
	}

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column
	private String title;

	@Column(columnDefinition = "TEXT")
	private String description;

	@Column
	private String location;

	@Column
	private LocalDateTime eventDate;

	private LocalDateTime eventEndAt;

	private Instant cancelledAt;

	@Column(name = "image_url")
	private String imageUrl;

	/** Assigned only by the operator's demo seed, never by API input. */
	@com.fasterxml.jackson.annotation.JsonProperty(
			access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
	@Column(name = "dataset", nullable = false, updatable = false, insertable = false)
	private String dataset;

	@Column(name = "max_tickets_per_order", nullable = false)
	private Integer maxTicketsPerOrder;

	private Instant salesStartAt;

	private Instant salesEndAt;

	@Column(nullable = false, length = 20)
	private String publicationStatus = "DRAFT";

	private String category;

	private String mapUrl;

	private String contactInfo;

	@Column(columnDefinition = "TEXT")
	private String terms;

	@Column(nullable = false)
	private Boolean featured = false;

	@Column(nullable = false)
	private Integer draftRevision = 0;

	@Version
	@Column(nullable = false)
	private Integer version = 0;

	@CreationTimestamp
	@Column(name = "created_at", updatable = false)
	private LocalDateTime createdAt;

	@OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
	@JsonManagedReference
	private List<TicketCategory> ticketCategories = new ArrayList<>();

}
