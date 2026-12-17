package com.ticketbooking.event_service.repository;

import com.ticketbooking.event_service.entity.TicketCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

import java.util.UUID;

public interface TicketCategoryRepository extends JpaRepository<TicketCategory, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from TicketCategory c where c.id = :id")
	Optional<TicketCategory> findLockedById(@Param("id") UUID id);

}
