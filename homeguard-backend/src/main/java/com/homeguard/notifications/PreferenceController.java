package com.homeguard.notifications;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.homeguard.common.api.ApiResponse;
import com.homeguard.common.web.CurrentUserId;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/v1/notification-preferences")
class PreferenceController {

	record UpdateRequest(@NotNull Long householdId, @NotNull Boolean receiveEscalations,
			@NotNull Boolean escalateMyActivities, @NotNull @Min(1) @Max(120) Integer delayMin) {
	}

	private final PreferenceService preferences;

	PreferenceController(PreferenceService preferences) {
		this.preferences = preferences;
	}

	@GetMapping
	ApiResponse<PreferenceSettings> get(@CurrentUserId Long userId, @RequestParam Long householdId) {
		return ApiResponse.of(preferences.get(householdId, userId));
	}

	@PutMapping
	ApiResponse<PreferenceSettings> update(@CurrentUserId Long userId, @Valid @RequestBody UpdateRequest request) {
		return ApiResponse.of(preferences.update(request.householdId(), userId, new PreferenceSettings(
				request.receiveEscalations(), request.escalateMyActivities(), request.delayMin())));
	}

}
