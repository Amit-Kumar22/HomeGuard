package com.homeguard.activities;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.homeguard.common.persistence.BaseEntity;
import com.homeguard.reminders.ReminderRule;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "activities")
public class Activity extends BaseEntity {

	@Column(name = "client_id")
	private String clientId;

	@Column(name = "household_id")
	private Long householdId;

	@Column(name = "started_by")
	private Long startedBy;

	@Column(name = "origin_device_id")
	private Long originDeviceId;

	@Column(name = "template_id")
	private Long templateId;

	private String title;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private ActivityPriority priority;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private ActivityStatus status = ActivityStatus.ACTIVE;

	@Column(name = "started_at")
	private Instant startedAt;

	/** Start of the current batch of reminders. */
	@Column(name = "first_reminder_at")
	private Instant firstReminderAt;

	@Column(name = "snoozed_until")
	private Instant snoozedUntil;

	@Column(name = "escalate_at")
	private Instant escalateAt;

	@Column(name = "expires_at")
	private Instant expiresAt;

	@Column(name = "ended_at")
	private Instant endedAt;

	@Column(name = "ended_by")
	private Long endedBy;

	/** Rises with every new batch, so alarms and pushes of an older batch can be recognised. */
	@Column(name = "schedule_version")
	private int scheduleVersion = 1;

	@Version
	@Column(name = "row_version")
	private long rowVersion;

	protected Activity() {
	}

	Activity(String clientId, Long householdId, Long startedBy, Long originDeviceId, Long templateId, String title,
			ActivityPriority priority, Instant startedAt, ReminderRule rule) {
		this.clientId = clientId;
		this.householdId = householdId;
		this.startedBy = startedBy;
		this.originDeviceId = originDeviceId;
		this.templateId = templateId;
		this.title = title;
		this.priority = priority;
		this.startedAt = startedAt;
		schedule(rule.firstReminderAfter(startedAt), rule);
	}

	/**
	 * True when an action taken at this time may still change the activity. A phone can report late
	 * that someone acted before the server expired the activity, and the person wins.
	 */
	boolean accepts(Instant actedAt) {
		return status.isOpen() || (status == ActivityStatus.EXPIRED && actedAt.isBefore(endedAt));
	}

	void end(ActivityStatus finalStatus, Long userId, Instant at) {
		status = finalStatus;
		endedBy = userId;
		endedAt = at;
		snoozedUntil = null;
		escalateAt = null;
	}

	void snoozeUntil(Instant until, ReminderRule rule) {
		reschedule(until, rule);
		status = ActivityStatus.SNOOZED;
		snoozedUntil = until;
	}

	void extend(Instant from, ReminderRule rule) {
		reschedule(rule.firstReminderAfter(from), rule);
		status = ActivityStatus.ACTIVE;
		snoozedUntil = null;
	}

	void wake() {
		status = ActivityStatus.ACTIVE;
		snoozedUntil = null;
	}

	public void escalationHandled() {
		escalateAt = null;
	}

	private void reschedule(Instant firstReminder, ReminderRule rule) {
		scheduleVersion++;
		endedAt = null;
		endedBy = null;
		schedule(firstReminder, rule);
	}

	private void schedule(Instant firstReminder, ReminderRule rule) {
		firstReminderAt = firstReminder;
		escalateAt = rule.escalationFor(firstReminder);
		expiresAt = rule.expiryFor(firstReminder);
	}

	public String getClientId() {
		return clientId;
	}

	public Long getHouseholdId() {
		return householdId;
	}

	public Long getStartedBy() {
		return startedBy;
	}

	public Long getOriginDeviceId() {
		return originDeviceId;
	}

	Long getTemplateId() {
		return templateId;
	}

	public String getTitle() {
		return title;
	}

	ActivityPriority getPriority() {
		return priority;
	}

	public ActivityStatus getStatus() {
		return status;
	}

	Instant getStartedAt() {
		return startedAt;
	}

	Instant getFirstReminderAt() {
		return firstReminderAt;
	}

	Instant getSnoozedUntil() {
		return snoozedUntil;
	}

	public Instant getEscalateAt() {
		return escalateAt;
	}

	Instant getExpiresAt() {
		return expiresAt;
	}

	Instant getEndedAt() {
		return endedAt;
	}

	Long getEndedBy() {
		return endedBy;
	}

	public int getScheduleVersion() {
		return scheduleVersion;
	}

}
