package com.homeguard.notifications;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import org.hibernate.validator.constraints.UUID;

import com.homeguard.common.web.CurrentUserId;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/devices")
class DeviceController {

	/** The push token is missing when notifications are not permitted yet. */
	record RegisterRequest(@NotNull @UUID String installationId,
			@Size(min = 1, max = 512) String fcmToken, @Size(max = 120) String model,
			@Size(max = 40) String appVersion) {
	}

	record UnregisterRequest(@NotNull @UUID String installationId) {
	}

	private final DeviceService devices;

	DeviceController(DeviceService devices) {
		this.devices = devices;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void register(@CurrentUserId Long userId, @Valid @RequestBody RegisterRequest request) {
		devices.register(userId, request.installationId(), request.fcmToken(), request.model(),
				request.appVersion());
	}

	@PostMapping("/unregister")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void unregister(@CurrentUserId Long userId, @Valid @RequestBody UnregisterRequest request) {
		devices.unregister(userId, request.installationId());
	}

}
