package com.homeguard.reminders;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface ReminderDeliveryRepository extends JpaRepository<ReminderDelivery, Long> {

	@Query("select d.id from ReminderDelivery d where d.status = PENDING and d.nextAttemptAt <= :now order by d.id")
	List<Long> findDue(Instant now);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select d from ReminderDelivery d where d.id = :id")
	Optional<ReminderDelivery> findLocked(Long id);

}
