package com.homeguard.activities;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.homeguard.common.api.ApiResponse;
import com.homeguard.common.api.PageResponse;
import com.homeguard.common.web.CurrentUserId;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/v1")
class ActivityController {

	/** When the person acted, which may be earlier than now for an offline phone. */
	record ActionRequest(Instant occurredAt) {
	}

	record SnoozeRequest(@NotNull @Min(1) @Max(60) Integer minutes, Instant occurredAt) {
	}

	private final ActivityService activities;

	ActivityController(ActivityService activities) {
		this.activities = activities;
	}

	@GetMapping("/activity-templates")
	ApiResponse<List<TemplateResponse>> templates(@CurrentUserId Long userId, @RequestParam Long householdId) {
		return ApiResponse.of(activities.templates(householdId, userId));
	}

	@PostMapping("/activities/start")
	@ResponseStatus(HttpStatus.CREATED)
	ApiResponse<ActivityResponse> start(@CurrentUserId Long userId,
			@Valid @RequestBody StartActivityRequest request) {
		return ApiResponse.of(activities.start(request, userId));
	}

	@GetMapping("/activities/active")
	ApiResponse<List<ActivityResponse>> active(@CurrentUserId Long userId, @RequestParam Long householdId) {
		return ApiResponse.of(activities.active(householdId, userId));
	}

	@GetMapping("/activities/history")
	ApiResponse<PageResponse<ActivityResponse>> history(@CurrentUserId Long userId, @RequestParam Long householdId,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.of(activities.history(householdId, page, size, userId));
	}

	@GetMapping("/activities/{id}")
	ApiResponse<ActivityResponse> get(@CurrentUserId Long userId, @PathVariable Long id) {
		return ApiResponse.of(activities.get(id, userId));
	}

	@PostMapping("/activities/{id}/complete")
	ApiResponse<ActivityResponse> complete(@CurrentUserId Long userId, @PathVariable Long id,
			@RequestBody(required = false) ActionRequest request) {
		return ApiResponse.of(activities.end(id, ActivityStatus.COMPLETED, time(request), userId));
	}

	@PostMapping("/activities/{id}/cancel")
	ApiResponse<ActivityResponse> cancel(@CurrentUserId Long userId, @PathVariable Long id,
			@RequestBody(required = false) ActionRequest request) {
		return ApiResponse.of(activities.end(id, ActivityStatus.CANCELLED, time(request), userId));
	}

	@PostMapping("/activities/{id}/snooze")
	ApiResponse<ActivityResponse> snooze(@CurrentUserId Long userId, @PathVariable Long id,
			@Valid @RequestBody SnoozeRequest request) {
		return ApiResponse.of(activities.snooze(id, request.minutes(), request.occurredAt(), userId));
	}

	@PostMapping("/activities/{id}/extend")
	ApiResponse<ActivityResponse> extend(@CurrentUserId Long userId, @PathVariable Long id,
			@RequestBody(required = false) ActionRequest request) {
		return ApiResponse.of(activities.extend(id, time(request), userId));
	}

	private static Instant time(ActionRequest request) {
		return request == null ? null : request.occurredAt();
	}

}
