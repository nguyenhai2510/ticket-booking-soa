package com.ticketbooking.booking_service.dto;

import com.ticketbooking.booking_service.entity.BookingStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BookingResponse {

	private UUID id;

	private UUID userId;

	private UUID eventId;

	private String dataset;

	private BigDecimal totalAmount;

	private BookingStatus status;

	private Instant bookingTime;

	private Instant reservedUntil;
	private Instant serverTime;
	private String paymentState;
	public Instant getServerTime() { return serverTime; }
	public void setServerTime(Instant serverTime) { this.serverTime = serverTime; }
	public String getPaymentState() { return paymentState; }
	public void setPaymentState(String paymentState) { this.paymentState = paymentState; }
	private String contactName;
	private String contactEmail;
	private String contactPhone;
	public String getContactName() { return contactName; }
	public void setContactName(String contactName) { this.contactName = contactName; }
	public String getContactEmail() { return contactEmail; }
	public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
	public String getContactPhone() { return contactPhone; }
	public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }

	private List<BookingItemResponse> items = new ArrayList<>();

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public UUID getUserId() {
		return userId;
	}

	public void setUserId(UUID userId) {
		this.userId = userId;
	}

	public UUID getEventId() {
		return eventId;
	}

	public void setEventId(UUID eventId) {
		this.eventId = eventId;
	}

	public String getDataset() {
		return dataset;
	}

	public void setDataset(String dataset) {
		this.dataset = dataset;
	}

	public BigDecimal getTotalAmount() {
		return totalAmount;
	}

	public void setTotalAmount(BigDecimal totalAmount) {
		this.totalAmount = totalAmount;
	}

	public BookingStatus getStatus() {
		return status;
	}

	public void setStatus(BookingStatus status) {
		this.status = status;
	}

	public Instant getBookingTime() {
		return bookingTime;
	}

	public void setBookingTime(Instant bookingTime) {
		this.bookingTime = bookingTime;
	}

	public Instant getReservedUntil() {
		return reservedUntil;
	}

	public void setReservedUntil(Instant reservedUntil) {
		this.reservedUntil = reservedUntil;
	}

	public List<BookingItemResponse> getItems() {
		return items;
	}

	public void setItems(List<BookingItemResponse> items) {
		this.items = items;
	}

}
