package com.ticketbooking.booking_service.service;

import com.ticketbooking.booking_service.dto.BookingResponse;
import com.ticketbooking.booking_service.exception.BookingNotFoundException;
import com.ticketbooking.booking_service.mapper.BookingMapper;
import com.ticketbooking.booking_service.repository.BookingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Value;

import java.util.UUID;

@Service
public class BookingQueryService {

	private final BookingRepository bookingRepository;

	private final BookingExpiryService bookingExpiryService;
	private final JdbcTemplate db;
	private final String webhookKey;
	private final SepayPaymentService payments;

	public BookingQueryService(BookingRepository bookingRepository, BookingExpiryService bookingExpiryService,
			JdbcTemplate db, @Value("${eventpass.sepay.api-key:}") String webhookKey, SepayPaymentService payments) {
		this.bookingRepository = bookingRepository;
		this.bookingExpiryService = bookingExpiryService;
		this.db = db;
		this.webhookKey = webhookKey;
		this.payments = payments;
	}

	@Transactional
	public BookingResponse getById(UUID bookingId) {
		BookingResponse response = bookingRepository.findByIdWithItems(bookingId)
			.map(bookingExpiryService::expireIfDue)
			.map(BookingMapper::toResponse)
			.orElseThrow(() -> new BookingNotFoundException(bookingId));
		boolean confirmed = response.getStatus() == com.ticketbooking.booking_service.entity.BookingStatus.CONFIRMED;
		boolean demo = payments.simulatorAvailable(response.getDataset());
		if (webhookKey.isBlank() && !demo) response.setPaymentState(confirmed ? "CONFIRMED" : "UNAVAILABLE");
		else {
			String state = db.queryForObject("""
					SELECT CASE WHEN bool_or(outcome='REVIEW') THEN 'REVIEW'
					 WHEN bool_or(outcome IN ('PENDING','PENDING_ADMIN')) THEN 'PROCESSING'
					 WHEN bool_or(outcome='MATCHED') THEN 'MATCHED'
					 ELSE 'WAITING' END
					FROM sepay_transactions WHERE booking_id=? AND transfer_type='in' AND (provider_id < 0)=?
					""", String.class, bookingId, demo);
			if ("MATCHED".equals(state)) state = confirmed ? "CONFIRMED" : "PROCESSING";
			else if (confirmed && "WAITING".equals(state)) state = "CONFIRMED";
			response.setPaymentState(state);
		}
		response.setServerTime(java.time.Instant.now());
		return response;
	}

	@Transactional
	public java.util.List<BookingResponse> getForUser(UUID userId) {
		return bookingRepository.findTop100ByUserIdOrderByBookingTimeDesc(userId).stream()
				.map(booking -> getById(booking.getId())).toList();
	}

}
