package com.ticketbooking.user_service.repository;

import com.ticketbooking.user_service.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<User> findLockedById(UUID id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<User> findLockedByEmailIgnoreCase(String email);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<User> findByVerificationHash(String hash);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<User> findByResetHash(String hash);

	Optional<User> findByGoogleSubject(String subject);

	Optional<User> findByUsername(String username);

	Optional<User> findByEmailIgnoreCase(String email);

	boolean existsByUsername(String username);

	boolean existsByEmailIgnoreCase(String email);

}
