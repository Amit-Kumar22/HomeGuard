package com.homeguard.notifications;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.household.HouseholdAccess;

@Service
@Transactional
public class PreferenceService {

	private final NotificationPreferenceRepository preferences;

	private final HouseholdAccess access;

	PreferenceService(NotificationPreferenceRepository preferences, HouseholdAccess access) {
		this.preferences = preferences;
		this.access = access;
	}

	/** Defaults apply until the member saves their own choice. */
	@Transactional(readOnly = true)
	public PreferenceSettings get(Long householdId, Long userId) {
		access.requireMember(householdId, userId);
		return preferences.findByHouseholdIdAndUserId(householdId, userId)
			.map(NotificationPreference::settings)
			.orElse(PreferenceSettings.DEFAULTS);
	}

	PreferenceSettings update(Long householdId, Long userId, PreferenceSettings settings) {
		access.requireMember(householdId, userId);
		NotificationPreference preference = preferences.findByHouseholdIdAndUserId(householdId, userId)
			.orElseGet(() -> new NotificationPreference(householdId, userId));
		preference.update(settings);
		return preferences.save(preference).settings();
	}

}
