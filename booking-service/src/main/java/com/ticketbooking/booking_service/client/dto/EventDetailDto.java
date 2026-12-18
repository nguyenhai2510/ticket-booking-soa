package com.ticketbooking.booking_service.client.dto;

import java.time.LocalDateTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class EventDetailDto {

	private UUID id;

	private String title;

	private String dataset = "REAL";
	public String getDataset() { return dataset; }
	public void setDataset(String dataset) { this.dataset = dataset; }

	private String description;

	private String location;

	private LocalDateTime eventDate;
	private String publicationStatus;
	public String getPublicationStatus() { return publicationStatus; }
	public void setPublicationStatus(String publicationStatus) { this.publicationStatus = publicationStatus; }

	private String imageUrl;

	private Integer maxTicketsPerOrder;

	private Instant salesStartAt;

	private Instant salesEndAt;

	public Instant getSalesStartAt() { return salesStartAt; }

	public void setSalesStartAt(Instant salesStartAt) { this.salesStartAt = salesStartAt; }

	public Instant getSalesEndAt() { return salesEndAt; }

	public void setSalesEndAt(Instant salesEndAt) { this.salesEndAt = salesEndAt; }

	public Integer getMaxTicketsPerOrder() {
		return maxTicketsPerOrder;
	}

	public void setMaxTicketsPerOrder(Integer maxTicketsPerOrder) {
		this.maxTicketsPerOrder = maxTicketsPerOrder;
	}

	private List<TicketCategoryDto> ticketCategories = new ArrayList<>();

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getLocation() {
		return location;
	}

	public void setLocation(String location) {
		this.location = location;
	}

	public LocalDateTime getEventDate() {
		return eventDate;
	}

	public void setEventDate(LocalDateTime eventDate) {
		this.eventDate = eventDate;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public void setImageUrl(String imageUrl) {
		this.imageUrl = imageUrl;
	}

	public List<TicketCategoryDto> getTicketCategories() {
		return ticketCategories;
	}

	public void setTicketCategories(List<TicketCategoryDto> ticketCategories) {
		this.ticketCategories = ticketCategories;
	}

}
