package com.homeguard.notifications;

import java.time.Instant;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** One installation of the app. It belongs to whoever signed in on it last. */
@Entity
@Table(name = "notification_devices")
public class NotificationDevice extends BaseEntity {

	@Column(name = "user_id")
	private Long userId;

	@Column(name = "installation_id")
	private String installationId;

	@Column(name = "fcm_token")
	private String fcmToken;

	private String model;

	@Column(name = "app_version")
	private String appVersion;

	@Column(name = "last_seen_at")
	private Instant lastSeenAt;

	private boolean active;

	protected NotificationDevice() {
	}

	NotificationDevice(String installationId) {
		this.installationId = installationId;
	}

	void register(Long userId, String fcmToken, String model, String appVersion, Instant now) {
		this.userId = userId;
		this.fcmToken = fcmToken;
		this.model = model;
		this.appVersion = appVersion;
		this.lastSeenAt = now;
		this.active = true;
	}

	public void deactivate() {
		active = false;
		fcmToken = null;
	}

	public Long getUserId() {
		return userId;
	}

	public String getFcmToken() {
		return fcmToken;
	}

	public boolean isActive() {
		return active;
	}

}
