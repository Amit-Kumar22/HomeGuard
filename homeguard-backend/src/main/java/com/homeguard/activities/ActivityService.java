package com.homeguard.activities;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.common.api.PageResponse;
import com.homeguard.common.error.ApiException;
import com.homeguard.history.ActivityAudit;
import com.homeguard.household.HouseholdAccess;
import com.homeguard.notifications.NotificationDevice;
import com.homeguard.notifications.NotificationDeviceRepository;
import com.homeguard.notifications.PreferenceService;
import com.homeguard.reminders.ReminderRule;
import com.homeguard.reminders.ReminderRuleRepository;

@Service
@Transactional
class ActivityService {

	private static final Set<ActivityStatus> OPEN = Set.of(ActivityStatus.ACTIVE, ActivityStatus.SNOOZED);

	private static final Set<ActivityStatus> ENDED = Set.of(ActivityStatus.COMPLETED, ActivityStatus.CANCELLED,
			ActivityStatus.EXPIRED);

	/** How late an offline phone may report a start. */
	private static final Duration OLDEST_START = Duration.ofDays(7);

	private final ActivityRepository activities;

	private final ActivityTemplateRepository templates;

	private final ReminderRuleRepository rules;

	private final NotificationDeviceRepository devices;

	private final PreferenceService preferences;

	private final HouseholdAccess access;

	private final ActivityMapper mapper;

	private final ActivityAudit audit;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	ActivityService(ActivityRepository activities, ActivityTemplateRepository templates, ReminderRuleRepository rules,
			NotificationDeviceRepository devices, PreferenceService preferences, HouseholdAccess access,
			ActivityMapper mapper, ActivityAudit audit, ApplicationEventPublisher events, Clock clock) {
		this.activities = activities;
		this.templates = templates;
		this.rules = rules;
		this.devices = devices;
		this.preferences = preferences;
		this.access = access;
		this.mapper = mapper;
		this.audit = audit;
		this.events = events;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<TemplateResponse> templates(Long householdId, Long userId) {
		access.requireMember(householdId, userId);
		return templates.findVisible(householdId).stream().map(TemplateResponse::from).toList();
	}

	public ActivityResponse start(StartActivityRequest request, Long userId) {
		access.requireMember(request.householdId(), userId);
		var existing = activities.findByClientId(request.clientId());
		if (existing.isPresent()) {
			Activity activity = existing.get();
			if (!activity.getStartedBy().equals(userId) || !activity.getHouseholdId().equals(request.householdId())) {
				throw ApiException.conflict("This activity id is already in use");
			}
			return mapper.toResponse(activity);
		}
		Instant now = clock.instant();
		Instant startedAt = request.startedAt().isAfter(now) ? now : request.startedAt();
		if (startedAt.isBefore(now.minus(OLDEST_START))) {
			throw ApiException.conflict("This activity started too long ago to be saved");
		}
		ActivityTemplate template = request.templateId() == null ? null
				: templates.findVisible(request.templateId(), request.householdId())
					.orElseThrow(() -> ApiException.notFound("Activity template"));
		ReminderRule rule = new ReminderRule(
				request.intervalMin() != null ? request.intervalMin()
						: template != null ? template.getDefaultIntervalMin() : 10,
				preferences.get(request.householdId(), userId));
		String title = request.title() != null && !request.title().isBlank() ? request.title().strip()
				: template.getTitle();
		ActivityPriority priority = request.priority() != null ? request.priority()
				: template != null ? template.getPriority() : ActivityPriority.NORMAL;
		Long deviceId = request.installationId() == null ? null
				: devices.findByInstallationIdAndUserId(request.installationId(), userId)
					.map(NotificationDevice::getId)
					.orElse(null);
		Activity activity = activities.saveAndFlush(new Activity(request.clientId(), request.householdId(), userId,
				deviceId, request.templateId(), title, priority, startedAt, rule));
		rule.assignTo(activity.getId());
		rules.saveAndFlush(rule);
		audit.record(activity.getId(), userId, "START", null, activity.getStatus(), startedAt);
		return mapper.toResponse(activity);
	}

	@Transactional(readOnly = true)
	public List<ActivityResponse> active(Long householdId, Long userId) {
		access.requireMember(householdId, userId);
		return mapper.toResponses(activities.findByHouseholdIdAndStatusInOrderByStartedAtDesc(householdId, OPEN));
	}

	@Transactional(readOnly = true)
	public PageResponse<ActivityResponse> history(Long householdId, int page, int size, Long userId) {
		access.requireMember(householdId, userId);
		Page<Activity> found = activities.findByHouseholdIdAndStatusInOrderByStartedAtDescIdDesc(householdId, ENDED,
				PageRequest.of(page, size));
		return new PageResponse<>(mapper.toResponses(found.getContent()), page, size, found.getTotalElements(),
				found.hasNext());
	}

	@Transactional(readOnly = true)
	public ActivityResponse get(Long id, Long userId) {
		Activity activity = activities.findById(id).orElseThrow(ActivityService::notFound);
		requireAccess(activity, userId);
		return mapper.toResponse(activity);
	}

	public ActivityResponse end(Long id, ActivityStatus finalStatus, Instant occurredAt, Long userId) {
		Activity activity = lock(id, userId);
		// Repeating the same action is harmless; the first person to finish it stays on record.
		if (activity.getStatus() != finalStatus) {
			Instant at = actionTime(activity, occurredAt);
			requireOpen(activity, at);
			ActivityStatus before = activity.getStatus();
			activity.end(finalStatus, userId, at);
			changed(activity, userId, finalStatus == ActivityStatus.COMPLETED ? "COMPLETE" : "CANCEL", before, at);
		}
		return mapper.toResponse(activity);
	}

	public ActivityResponse snooze(Long id, int minutes, Instant occurredAt, Long userId) {
		Activity activity = lock(id, userId);
		Instant at = actionTime(activity, occurredAt);
		Instant until = at.plus(Duration.ofMinutes(minutes));
		requireOpen(activity, at);
		if (!until.equals(activity.getSnoozedUntil())) {
			ActivityStatus before = activity.getStatus();
			activity.snoozeUntil(until, rule(activity));
			changed(activity, userId, "SNOOZE", before, at);
		}
		return mapper.toResponse(activity);
	}

	/** Explicitly schedules one more finite batch. */
	public ActivityResponse extend(Long id, Instant occurredAt, Long userId) {
		Activity activity = lock(id, userId);
		Instant at = actionTime(activity, occurredAt);
		requireOpen(activity, at);
		ReminderRule rule = rule(activity);
		if (!rule.firstReminderAfter(at).equals(activity.getFirstReminderAt())) {
			ActivityStatus before = activity.getStatus();
			activity.extend(at, rule);
			changed(activity, userId, "EXTEND", before, at);
		}
		return mapper.toResponse(activity);
	}

	/** Expires one activity, or wakes it from a finished snooze. */
	public void sweep(Long id) {
		Instant now = clock.instant();
		Activity activity = activities.findLocked(id).orElseThrow(ActivityService::notFound);
		if (!activity.getStatus().isOpen()) {
			return;
		}
		ActivityStatus before = activity.getStatus();
		if (!now.isBefore(activity.getExpiresAt())) {
			Instant at = activity.getExpiresAt();
			activity.end(ActivityStatus.EXPIRED, null, at);
			changed(activity, null, "EXPIRE", before, at);
		}
		else if (before == ActivityStatus.SNOOZED && !now.isBefore(activity.getSnoozedUntil())) {
			Instant at = activity.getSnoozedUntil();
			activity.wake();
			audit.record(id, null, "WAKE", before, activity.getStatus(), at);
		}
	}

	private void changed(Activity activity, Long actorId, String action, ActivityStatus before, Instant at) {
		audit.record(activity.getId(), actorId, action, before, activity.getStatus(), at);
		events.publishEvent(new ActivityChanged(activity.getId(), actorId));
	}

	private Activity lock(Long id, Long userId) {
		Activity activity = activities.findLocked(id).orElseThrow(ActivityService::notFound);
		requireAccess(activity, userId);
		return activity;
	}

	private void requireAccess(Activity activity, Long userId) {
		if (!access.isMember(activity.getHouseholdId(), userId)) {
			throw notFound();
		}
	}

	/** Phones report when the person acted. Keep that within what is possible. */
	private Instant actionTime(Activity activity, Instant occurredAt) {
		Instant now = clock.instant();
		Instant at = occurredAt == null || occurredAt.isAfter(now) ? now : occurredAt;
		return at.isBefore(activity.getStartedAt()) ? activity.getStartedAt() : at;
	}

	private static void requireOpen(Activity activity, Instant at) {
		if (!activity.accepts(at)) {
			throw ApiException.conflict("This activity is already " + activity.getStatus().name().toLowerCase());
		}
	}

	private ReminderRule rule(Activity activity) {
		return rules.findByActivityId(activity.getId()).orElseThrow();
	}

	private static ApiException notFound() {
		return ApiException.notFound("Activity");
	}

}
