package com.homeguard.notifications;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class DeviceService {

	private final NotificationDeviceRepository devices;

	private final Clock clock;

	DeviceService(NotificationDeviceRepository devices, Clock clock) {
		this.devices = devices;
		this.clock = clock;
	}

	void register(Long userId, String installationId, String fcmToken, String model, String appVersion) {
		if (fcmToken != null) {
			devices.releaseToken(fcmToken, installationId);
		}
		NotificationDevice device = devices.findByInstallationId(installationId)
			.orElseGet(() -> new NotificationDevice(installationId));
		device.register(userId, fcmToken, model, appVersion, clock.instant());
		devices.save(device);
	}

	void unregister(Long userId, String installationId) {
		devices.findByInstallationIdAndUserId(installationId, userId).ifPresent(NotificationDevice::deactivate);
	}

}
