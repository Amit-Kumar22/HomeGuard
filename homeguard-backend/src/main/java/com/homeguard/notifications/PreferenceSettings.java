package com.homeguard.notifications;

/** delayMin counts from the first reminder. */
public record PreferenceSettings(boolean receiveEscalations, boolean escalateMyActivities, int delayMin) {

	static final PreferenceSettings DEFAULTS = new PreferenceSettings(true, true, 10);

}
