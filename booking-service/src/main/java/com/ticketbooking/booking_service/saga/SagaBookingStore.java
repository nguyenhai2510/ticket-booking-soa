package com.ticketbooking.booking_service.saga;

import com.ticketbooking.booking_service.config.BookingReservationProperties;
import com.ticketbooking.booking_service.dto.BookingResponse;
import com.ticketbooking.booking_service.entity.Booking;
import com.ticketbooking.booking_service.entity.BookingItem;
import com.ticketbooking.booking_service.entity.BookingStatus;
import com.ticketbooking.booking_service.exception.BookingNotFoundException;
import com.ticketbooking.booking_service.mapper.BookingMapper;
import com.ticketbooking.booking_service.repository.BookingRepository;
import com.ticketbooking.booking_service.service.BookingValidationService.ValidatedLine;
import com.ticketbooking.booking_service.client.EventInventoryClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Persists saga state in independent transactions so FAILED/COMPENSATING survive rollback
 * of the orchestrating call when Feign steps fail.
 */
@Service
public class SagaBookingStore {

	private final BookingRepository bookingRepository;

	private final BookingReservationProperties reservationProperties;

	private final EventInventoryClient inventory;

	public SagaBookingStore(BookingRepository bookingRepository, BookingReservationProperties reservationProperties,
			EventInventoryClient inventory) {
		this.bookingRepository = bookingRepository;
		this.reservationProperties = reservationProperties;
		this.inventory = inventory;
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public Booking createPending(UUID userId, UUID eventId, BigDecimal totalAmount, List<ValidatedLine> lines) {
		return createPending(userId, eventId, totalAmount, lines, null, null, null);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public Booking createPending(UUID userId, UUID eventId, BigDecimal totalAmount, List<ValidatedLine> lines,
			String contactName, String contactEmail, String contactPhone) {
		return createPending(userId, eventId, totalAmount, lines, contactName, contactEmail, contactPhone, "REAL");
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public Booking createPending(UUID userId, UUID eventId, BigDecimal totalAmount, List<ValidatedLine> lines,
			String contactName, String contactEmail, String contactPhone, String dataset) {
		Booking booking = new Booking();
		booking.setUserId(userId);
		booking.setEventId(eventId);
		if (!java.util.Set.of("REAL", "DEMO", "ACCEPTANCE").contains(dataset))
			throw new IllegalArgumentException("Invalid event dataset");
		booking.setDataset(dataset);
		booking.setStatus(BookingStatus.PENDING);
		booking.setTotalAmount(totalAmount);
		booking.setContactName(contactName == null ? null : contactName.trim());
		booking.setContactEmail(contactEmail);
		booking.setContactPhone(contactPhone == null ? null : contactPhone.trim());

		for (ValidatedLine line : lines) {
			BookingItem item = new BookingItem();
			item.setTicketCategoryId(line.ticketCategoryId());
			item.setQuantity(line.quantity());
			item.setPrice(line.unitPrice());
			booking.addItem(item);
		}

		return bookingRepository.save(booking);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public BookingResponse markStatus(UUID bookingId, BookingStatus status) {
		Booking booking = bookingRepository.findLockedById(bookingId)
			.orElseThrow(() -> new BookingNotFoundException(bookingId));
		if (booking.getStatus() != BookingStatus.PENDING)
			return BookingMapper.toResponse(booking);
		booking.setStatus(status);
		if (status != BookingStatus.RESERVED) {
			booking.setReservedUntil(null);
		}
		return BookingMapper.toResponse(bookingRepository.save(booking));
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public BookingResponse markReserved(UUID bookingId) {
		Booking booking = bookingRepository.findLockedById(bookingId)
			.orElseThrow(() -> new BookingNotFoundException(bookingId));
		if (booking.getStatus() != BookingStatus.PENDING)
			return BookingMapper.toResponse(booking);
		booking.setStatus(BookingStatus.RESERVED);
		booking.setReservedUntil(Instant.now()
			.plus(java.time.Duration.ofMinutes(reservationProperties.getTimeoutMinutes()))
			.truncatedTo(java.time.temporal.ChronoUnit.MICROS));
		return BookingMapper.toResponse(bookingRepository.save(booking));
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void recoverReservation(UUID bookingId, Instant reservedAt) {
		Booking booking = bookingRepository.findLockedById(bookingId)
			.orElseThrow(() -> new BookingNotFoundException(bookingId));
		if (booking.getStatus() != BookingStatus.PENDING)
			return;
		booking.setStatus(BookingStatus.RESERVED);
		booking
			.setReservedUntil(reservedAt.plus(java.time.Duration.ofMinutes(reservationProperties.getTimeoutMinutes()))
				.truncatedTo(java.time.temporal.ChronoUnit.MICROS));
		bookingRepository.save(booking);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void abandonStalePending(UUID bookingId) {
		Booking booking = bookingRepository.findLockedById(bookingId)
			.orElseThrow(() -> new BookingNotFoundException(bookingId));
		if (booking.getStatus() != BookingStatus.PENDING || booking.getBookingTime()
			.isAfter(Instant.now().minus(java.time.Duration.ofMinutes(reservationProperties.getTimeoutMinutes()))))
			return;
		inventory.abandon(InventoryRequestMapper.fromBooking(booking));
		booking.setStatus(BookingStatus.FAILED);
		bookingRepository.save(booking);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void recoverCompensating(UUID bookingId) {
		Booking booking = bookingRepository.findLockedById(bookingId)
			.orElseThrow(() -> new BookingNotFoundException(bookingId));
		if (booking.getStatus() != BookingStatus.COMPENSATING)
			return;
		inventory.release(InventoryRequestMapper.fromBooking(booking));
		booking.setStatus(BookingStatus.CANCELLED);
		bookingRepository.save(booking);
	}

}
