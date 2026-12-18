package com.ticketbooking.booking_service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

import java.util.List;
import java.util.UUID;
import java.math.BigDecimal;

public class CreateBookingRequest {

	@NotNull
	private UUID userId;

	@NotNull
	private UUID eventId;

	@NotEmpty
	@Valid
	private List<CreateBookingItemRequest> items;

	@NotBlank @Size(max = 120)
	private String contactName;

	@NotBlank @Pattern(regexp = "^(?=(?:\\D*\\d){8,15}\\D*$)[0-9+() .-]{8,25}$")
	private String contactPhone;

	// Set from the verified account by BookingController; never trust the client.
	private String contactEmail;
	private BigDecimal expectedTotal;
	public BigDecimal getExpectedTotal() { return expectedTotal; }
	public void setExpectedTotal(BigDecimal expectedTotal) { this.expectedTotal = expectedTotal; }

	public String getContactName() { return contactName; }
	public void setContactName(String contactName) { this.contactName = contactName; }
	public String getContactPhone() { return contactPhone; }
	public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
	public String getContactEmail() { return contactEmail; }
	public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }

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

	public List<CreateBookingItemRequest> getItems() {
		return items;
	}

	public void setItems(List<CreateBookingItemRequest> items) {
		this.items = items;
	}

}
