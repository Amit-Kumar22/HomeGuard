package com.homeguard.reminders;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.activities.Activity;
import com.homeguard.activities.ActivityRepository;
import com.homeguard.history.ActivityAudit;
import com.homeguard.household.HouseholdAccess;
import com.homeguard.notifications.NotificationDevice;
import com.homeguard.notifications.NotificationDeviceRepository;
import com.homeguard.notifications.PushSender;
import com.homeguard.users.UserRepository;

/** Tells the family when nobody has confirmed an activity. */
@Service
@Transactional
class EscalationService {

	private final ActivityRepository activities;

	private final NotificationDeviceRepository devices;

	private final ReminderDeliveryRepository deliveries;

	private final UserRepository users;

	private final HouseholdAccess access;

	private final ActivityAudit audit;

	private final PushSender push;

	private final Clock clock;

	EscalationService(ActivityRepository activities, NotificationDeviceRepository devices,
			ReminderDeliveryRepository deliveries, UserRepository users, HouseholdAccess access, ActivityAudit audit,
			PushSender push, Clock clock) {
		this.activities = activities;
		this.devices = devices;
		this.deliveries = deliveries;
		this.users = users;
		this.access = access;
		this.audit = audit;
		this.push = push;
		this.clock = clock;
	}

	/** Queues one alert per family phone, and clears the due time in the same transaction. */
	public void queue(Long activityId) {
		Instant now = clock.instant();
		Activity activity = activities.findLocked(activityId).orElseThrow();
		if (!activity.getStatus().isOpen() || activity.getEscalateAt() == null
				|| now.isBefore(activity.getEscalateAt())) {
			return;
		}
		for (NotificationDevice device : devices.findForEscalation(activity.getHouseholdId(),
				activity.getStartedBy())) {
			deliveries.save(new ReminderDelivery(activityId, device.getId(), device.getUserId(),
					activity.getScheduleVersion(), now));
		}
		activity.escalationHandled();
		audit.record(activityId, null, "ESCALATE", activity.getStatus(), activity.getStatus(), now);
	}

	/** Checks everything again right before sending, because someone may have answered meanwhile. */
	public void send(Long deliveryId) {
		ReminderDelivery delivery = deliveries.findLocked(deliveryId).orElseThrow();
		if (delivery.getStatus() != DeliveryStatus.PENDING) {
			return;
		}
		Activity activity = activities.findById(delivery.getActivityId()).orElseThrow();
		NotificationDevice device = devices.findById(delivery.getDeviceId()).orElseThrow();
		if (!activity.getStatus().isOpen() || activity.getScheduleVersion() != delivery.getScheduleVersion()) {
			delivery.skipped("Already answered");
			return;
		}
		if (!device.isActive() || device.getFcmToken() == null || !device.getUserId().equals(delivery.getRecipientId())
				|| !access.isMember(activity.getHouseholdId(), delivery.getRecipientId())) {
			delivery.skipped("The phone no longer belongs to this household");
			return;
		}
		if (!push.isEnabled()) {
			delivery.skipped("Push messages are not configured");
			return;
		}
		String starter = users.findById(activity.getStartedBy()).orElseThrow().getName();
		PushSender.Outcome outcome = push.alert(device.getFcmToken(), activity.getTitle() + ": not confirmed yet",
				"An activity reminder started by %1$s is still awaiting confirmation. Please contact %1$s and check the situation."
					.formatted(starter),
				"activity-" + activity.getId(), Map.of("type", "ESCALATION", "clientId", activity.getClientId()));
		switch (outcome.result()) {
			case SENT -> delivery.sent(outcome.messageId());
			case RETRY -> delivery.retryLater(outcome.error(), clock.instant());
			case REJECTED -> delivery.failed(outcome.error());
			case DEVICE_GONE -> {
				delivery.failed(outcome.error());
				device.deactivate();
			}
		}
	}

}
