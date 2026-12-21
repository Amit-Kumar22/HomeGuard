package com.homeguard.checklist;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "checklist_sessions")
class ChecklistSession extends BaseEntity {

	@Column(name = "checklist_id")
	private Long checklistId;

	@Column(name = "household_id")
	private Long householdId;

	@Column(name = "started_by")
	private Long startedBy;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private SessionStatus status;

	@Column(name = "started_at")
	private Instant startedAt;

	@Column(name = "completed_at")
	private Instant completedAt;

	protected ChecklistSession() {
	}

	ChecklistSession(Long checklistId, Long householdId, Long startedBy, SessionStatus status, Instant startedAt) {
		this.checklistId = checklistId;
		this.householdId = householdId;
		this.startedBy = startedBy;
		this.status = status;
		this.startedAt = startedAt;
	}

	void complete(Instant now) {
		status = SessionStatus.COMPLETED;
		completedAt = now;
	}

	Long getChecklistId() {
		return checklistId;
	}

	Long getHouseholdId() {
		return householdId;
	}

	Long getStartedBy() {
		return startedBy;
	}

	SessionStatus getStatus() {
		return status;
	}

	Instant getStartedAt() {
		return startedAt;
	}

	Instant getCompletedAt() {
		return completedAt;
	}

}
