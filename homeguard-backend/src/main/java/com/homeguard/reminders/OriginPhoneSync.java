package com.homeguard.reminders;

import java.util.Map;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.homeguard.activities.ActivityChanged;
import com.homeguard.activities.ActivityRepository;
import com.homeguard.notifications.NotificationDevice;
import com.homeguard.notifications.NotificationDeviceRepository;
import com.homeguard.notifications.PushSender;

/** Asks the phone that rings to sync, so its alarms stop when someone else answered. */
@Component
class OriginPhoneSync {

	private final ActivityRepository activities;

	private final NotificationDeviceRepository devices;

	private final PushSender push;

	OriginPhoneSync(ActivityRepository activities, NotificationDeviceRepository devices, PushSender push) {
		this.activities = activities;
		this.devices = devices;
		this.push = push;
	}

	@Async
	@TransactionalEventListener
	void onChange(ActivityChanged event) {
		// No actor means the server expired it, and by then the phone has no alarms left.
		if (event.actorId() == null || !push.isEnabled()) {
			return;
		}
		activities.findById(event.activityId())
			.filter(a -> a.getOriginDeviceId() != null)
			.flatMap(a -> devices.findById(a.getOriginDeviceId())
				.filter(d -> d.isActive() && d.getFcmToken() != null && d.getUserId().equals(a.getStartedBy())))
			.map(NotificationDevice::getFcmToken)
			.ifPresent(token -> push.sync(token, Map.of("type", "ACTIVITY_CHANGED")));
	}

}
