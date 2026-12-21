package com.homeguard.activities;

import java.time.Instant;
import java.util.List;

/** Reminders are due at firstReminderAt plus each offset, in minutes. */
public record ActivityResponse(Long id, String clientId, Long householdId, Long templateId, String title,
		ActivityPriority priority, ActivityStatus status, Person startedBy, Instant startedAt, int intervalMin,
		Instant firstReminderAt, List<Integer> reminderOffsetsMin, Instant snoozedUntil, Instant expiresAt,
		Instant endedAt, Person endedBy, int scheduleVersion) {

	public record Person(Long id, String name) {
	}

}
