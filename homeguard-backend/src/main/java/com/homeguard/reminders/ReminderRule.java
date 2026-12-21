package com.homeguard.reminders;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.homeguard.common.persistence.BaseEntity;
import com.homeguard.notifications.PreferenceSettings;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** The schedule an activity was started with. Later template or preference edits do not change it. */
@Entity
@Table(name = "reminder_rules")
public class ReminderRule extends BaseEntity {

	/** Minutes after the first reminder. Finite on purpose: the phone schedules exactly these alarms. */
	static final List<Integer> OFFSETS = List.of(0, 2, 5, 10, 15, 25, 35, 45, 60, 75);

	static final Duration EXPIRY_GRACE = Duration.ofMinutes(30);

	@Column(name = "activity_id")
	private Long activityId;

	@Column(name = "first_interval_min")
	private int firstIntervalMin;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "repeat_offsets")
	private List<Integer> repeatOffsets;

	@Column(name = "batch_size")
	private int batchSize;

	@Column(name = "escalation_enabled")
	private boolean escalationEnabled;

	@Column(name = "escalation_delay_min")
	private int escalationDelayMin;

	protected ReminderRule() {
	}

	public ReminderRule(int firstIntervalMin, PreferenceSettings owner) {
		this.firstIntervalMin = firstIntervalMin;
		this.repeatOffsets = OFFSETS;
		this.batchSize = OFFSETS.size();
		this.escalationEnabled = owner.escalateMyActivities();
		this.escalationDelayMin = owner.delayMin();
	}

	public void assignTo(Long activityId) {
		this.activityId = activityId;
	}

	public Instant firstReminderAfter(Instant start) {
		return start.plus(Duration.ofMinutes(firstIntervalMin));
	}

	/** Null when the starter does not want family alerts. */
	public Instant escalationFor(Instant firstReminder) {
		return escalationEnabled ? firstReminder.plus(Duration.ofMinutes(escalationDelayMin)) : null;
	}

	public Instant expiryFor(Instant firstReminder) {
		return firstReminder.plus(Duration.ofMinutes(repeatOffsets.getLast())).plus(EXPIRY_GRACE);
	}

	public Long getActivityId() {
		return activityId;
	}

	public int getFirstIntervalMin() {
		return firstIntervalMin;
	}

	public List<Integer> getRepeatOffsets() {
		return repeatOffsets;
	}

}
