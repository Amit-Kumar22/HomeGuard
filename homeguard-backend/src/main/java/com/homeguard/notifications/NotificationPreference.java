package com.homeguard.notifications;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "notification_preferences")
class NotificationPreference extends BaseEntity {

	@Column(name = "household_id")
	private Long householdId;

	@Column(name = "user_id")
	private Long userId;

	@Column(name = "receive_escalations")
	private boolean receiveEscalations;

	@Column(name = "escalate_my_activities")
	private boolean escalateMyActivities;

	@Column(name = "delay_min")
	private int delayMin;

	protected NotificationPreference() {
	}

	NotificationPreference(Long householdId, Long userId) {
		this.householdId = householdId;
		this.userId = userId;
	}

	void update(PreferenceSettings settings) {
		receiveEscalations = settings.receiveEscalations();
		escalateMyActivities = settings.escalateMyActivities();
		delayMin = settings.delayMin();
	}

	PreferenceSettings settings() {
		return new PreferenceSettings(receiveEscalations, escalateMyActivities, delayMin);
	}

	Long getUserId() {
		return userId;
	}

}
