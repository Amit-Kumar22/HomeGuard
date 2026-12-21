package com.homeguard.activities;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface ActivityRepository extends JpaRepository<Activity, Long> {

	Optional<Activity> findByClientId(String clientId);

	/** Actions, expiry and escalation all lock the row, so they cannot overlap. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from Activity a where a.id = :id")
	Optional<Activity> findLocked(Long id);

	List<Activity> findByHouseholdIdAndStatusInOrderByStartedAtDesc(Long householdId,
			Collection<ActivityStatus> statuses);

	Page<Activity> findByHouseholdIdAndStatusInOrderByStartedAtDescIdDesc(Long householdId,
			Collection<ActivityStatus> statuses, Pageable page);

	@Query("""
			select a.id from Activity a where (a.status in (ACTIVE, SNOOZED) and a.expiresAt <= :now)
			or (a.status = SNOOZED and a.snoozedUntil <= :now)""")
	List<Long> findDueForSweep(Instant now);

	@Query("select a.id from Activity a where a.status in (ACTIVE, SNOOZED) and a.escalateAt <= :now")
	List<Long> findDueForEscalation(Instant now);

}
