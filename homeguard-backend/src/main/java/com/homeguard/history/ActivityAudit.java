package com.homeguard.history;

import java.time.Instant;

import org.springframework.stereotype.Component;

/** Append-only record of who changed an activity, and when. */
@Component
public class ActivityAudit {

	private final ActivityAuditLogRepository logs;

	ActivityAudit(ActivityAuditLogRepository logs) {
		this.logs = logs;
	}

	/** A null actor means the system. */
	public void record(Long activityId, Long actorId, String action, Enum<?> from, Enum<?> to, Instant occurredAt) {
		logs.save(new ActivityAuditLog(activityId, actorId, action, from == null ? null : from.name(), to.name(),
				occurredAt));
	}

}
