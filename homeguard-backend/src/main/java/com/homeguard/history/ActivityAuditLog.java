package com.homeguard.history;

import java.time.Instant;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "activity_audit_logs")
class ActivityAuditLog extends BaseEntity {

	@Column(name = "activity_id", updatable = false)
	private Long activityId;

	@Column(name = "actor_id", updatable = false)
	private Long actorId;

	@Column(updatable = false)
	private String action;

	@Column(name = "from_status", updatable = false)
	private String fromStatus;

	@Column(name = "to_status", updatable = false)
	private String toStatus;

	@Column(name = "occurred_at", updatable = false)
	private Instant occurredAt;

	protected ActivityAuditLog() {
	}

	ActivityAuditLog(Long activityId, Long actorId, String action, String fromStatus, String toStatus,
			Instant occurredAt) {
		this.activityId = activityId;
		this.actorId = actorId;
		this.action = action;
		this.fromStatus = fromStatus;
		this.toStatus = toStatus;
		this.occurredAt = occurredAt;
	}

}
