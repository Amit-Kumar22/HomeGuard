package com.homeguard.activities;

import java.time.Instant;

import org.hibernate.validator.constraints.UUID;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Interval and priority default to the template's values. */
record StartActivityRequest(@NotNull @UUID String clientId, @NotNull Long householdId, Long templateId,
		@Size(max = 80) String title, @Min(1) @Max(1440) Integer intervalMin, ActivityPriority priority,
		@NotNull Instant startedAt, @UUID String installationId) {

	@AssertTrue(message = "choose a template or enter a title")
	boolean isTitleGiven() {
		return templateId != null || (title != null && !title.isBlank());
	}

}
