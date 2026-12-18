package com.ticketbooking.booking_service.repository;

import com.ticketbooking.booking_service.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BookingRepository extends JpaRepository<Booking, UUID> {

	boolean existsByIdAndUserId(UUID id, UUID userId);

	List<Booking> findTop100ByUserIdOrderByBookingTimeDesc(UUID userId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT b FROM Booking b WHERE b.id = :id")
	Optional<Booking> findLockedById(@Param("id") UUID id);

	@Query("SELECT b.id FROM Booking b WHERE b.status = com.ticketbooking.booking_service.entity.BookingStatus.PENDING AND b.bookingTime < :cutoff")
	List<UUID> findPendingBefore(@Param("cutoff") Instant cutoff);

	@Query("SELECT b.id FROM Booking b WHERE b.status = com.ticketbooking.booking_service.entity.BookingStatus.COMPENSATING")
	List<UUID> findCompensatingIds();

	@Query("SELECT b FROM Booking b LEFT JOIN FETCH b.items WHERE b.id = :id")
	Optional<Booking> findByIdWithItems(@Param("id") UUID id);

	@Query("""
			SELECT b FROM Booking b LEFT JOIN FETCH b.items
			WHERE b.status = com.ticketbooking.booking_service.entity.BookingStatus.RESERVED
			  AND b.reservedUntil IS NOT NULL AND b.reservedUntil < :now
			""")
	List<Booking> findExpiredReservations(@Param("now") Instant now);

}
