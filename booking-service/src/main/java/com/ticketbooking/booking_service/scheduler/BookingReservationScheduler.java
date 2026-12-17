package com.ticketbooking.booking_service.scheduler;

import com.ticketbooking.booking_service.service.BookingExpiryService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.ticketbooking.booking_service.repository.BookingRepository;
import com.ticketbooking.booking_service.client.EventInventoryClient;
import com.ticketbooking.booking_service.saga.SagaBookingStore;
import java.time.Instant;

@Component
public class BookingReservationScheduler {

	private final BookingExpiryService bookingExpiryService;
	private final BookingRepository bookings;
	private final EventInventoryClient inventory;
	private final SagaBookingStore store;
	private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(BookingReservationScheduler.class);

	public BookingReservationScheduler(BookingExpiryService bookingExpiryService, BookingRepository bookings,
			EventInventoryClient inventory, SagaBookingStore store) {
		this.bookingExpiryService = bookingExpiryService;
		this.bookings = bookings;
		this.inventory = inventory;
		this.store = store;
	}

	@Scheduled(fixedDelayString = "${booking.reservation.expiry-check-interval-ms:30000}")
	public void expireStaleReservations() {
		for (var id : bookings.findPendingBefore(Instant.now().minusSeconds(60))) {
			try {
				var status = inventory.status(id);
				if (status != null && "RESERVED".equals(status.state()) && status.reservedAt() != null)
					store.recoverReservation(id, status.reservedAt());
			}
			catch (Exception ex) {
				log.warn("Cannot reconcile pending booking {}: {}", id, ex.getMessage());
			}
		}
		for (var id : bookings.findPendingBefore(Instant.now().minusSeconds(300))) {
			try {
				store.abandonStalePending(id);
			}
			catch (Exception ex) {
				log.warn("Cannot abandon stale booking {}: {}", id, ex.getMessage());
			}
		}
		for (var id : bookings.findCompensatingIds()) {
			try {
				store.recoverCompensating(id);
			}
			catch (Exception ex) {
				log.warn("Cannot recover compensating booking {}: {}", id, ex.getMessage());
			}
		}
		bookingExpiryService.expireAllDue();
	}

}
