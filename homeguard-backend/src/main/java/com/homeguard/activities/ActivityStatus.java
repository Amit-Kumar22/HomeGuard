package com.homeguard.activities;

public enum ActivityStatus {

	ACTIVE, SNOOZED, COMPLETED, CANCELLED, EXPIRED;

	public boolean isOpen() {
		return this == ACTIVE || this == SNOOZED;
	}

}
