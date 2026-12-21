package com.homeguard.reminders;

import java.time.Duration;
import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/** One family alert to one phone. Serves as both the send queue and the delivery log. */
@Entity
@Table(name = "reminder_deliveries")
class ReminderDelivery extends BaseEntity {

	private static final int MAX_ATTEMPTS = 4;

	@Column(name = "activity_id")
	private Long activityId;

	@Column(name = "device_id")
	private Long deviceId;

	@Column(name = "recipient_id")
	private Long recipientId;

	@Column(name = "schedule_version")
	private int scheduleVersion;

	@Column(name = "escalation_level")
	private int escalationLevel = 1;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private DeliveryStatus status = DeliveryStatus.PENDING;

	private int attempts;

	@Column(name = "next_attempt_at")
	private Instant nextAttemptAt;

	@Column(name = "fcm_message_id")
	private String fcmMessageId;

	private String error;

	protected ReminderDelivery() {
	}

	ReminderDelivery(Long activityId, Long deviceId, Long recipientId, int scheduleVersion, Instant now) {
		this.activityId = activityId;
		this.deviceId = deviceId;
		this.recipientId = recipientId;
		this.scheduleVersion = scheduleVersion;
		this.nextAttemptAt = now;
	}

	void sent(String messageId) {
		attempts++;
		fcmMessageId = messageId;
		finish(DeliveryStatus.SENT, null);
	}

	void failed(String reason) {
		attempts++;
		finish(DeliveryStatus.FAILED, reason);
	}

	void skipped(String reason) {
		finish(DeliveryStatus.SKIPPED, reason);
	}

	/** Waits 30 seconds, then 1 and 2 minutes, and then gives up. */
	void retryLater(String reason, Instant now) {
		if (attempts + 1 >= MAX_ATTEMPTS) {
			failed(reason);
			return;
		}
		nextAttemptAt = now.plus(Duration.ofSeconds(30L << attempts));
		attempts++;
		error = shorten(reason);
	}

	private void finish(DeliveryStatus result, String reason) {
		status = result;
		nextAttemptAt = null;
		error = shorten(reason);
	}

	private static String shorten(String reason) {
		return reason == null || reason.length() <= 500 ? reason : reason.substring(0, 500);
	}

	Long getActivityId() {
		return activityId;
	}

	Long getDeviceId() {
		return deviceId;
	}

	Long getRecipientId() {
		return recipientId;
	}

	int getScheduleVersion() {
		return scheduleVersion;
	}

	DeliveryStatus getStatus() {
		return status;
	}

}
