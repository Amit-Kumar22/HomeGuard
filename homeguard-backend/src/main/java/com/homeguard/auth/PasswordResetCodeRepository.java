package com.homeguard.auth;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, Long> {

	/** Only the newest code counts. Locked so parallel guesses cannot exceed the attempt limit. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<PasswordResetCode> findFirstByUserIdOrderByIdDesc(Long userId);

}
