package com.homeguard.checklist;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface ChecklistSessionRepository extends JpaRepository<ChecklistSession, Long> {

	/** Locked so an item cannot change while the session is being completed. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from ChecklistSession s where s.id = :id")
	Optional<ChecklistSession> findLocked(Long id);

	Optional<ChecklistSession> findFirstByHouseholdIdAndChecklistIdAndStatusOrderByIdDesc(Long householdId,
			Long checklistId, SessionStatus status);

	Page<ChecklistSession> findByHouseholdIdOrderByStartedAtDescIdDesc(Long householdId, Pageable page);

}
