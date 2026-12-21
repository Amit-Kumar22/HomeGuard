package com.homeguard.activities;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import com.homeguard.reminders.ReminderRule;
import com.homeguard.reminders.ReminderRuleRepository;
import com.homeguard.users.User;
import com.homeguard.users.UserRepository;

/** Loads names and rules for a whole list at once. */
@Component
class ActivityMapper {

	private final UserRepository users;

	private final ReminderRuleRepository rules;

	private final Clock clock;

	ActivityMapper(UserRepository users, ReminderRuleRepository rules, Clock clock) {
		this.users = users;
		this.rules = rules;
		this.clock = clock;
	}

	ActivityResponse toResponse(Activity activity) {
		return toResponses(List.of(activity)).getFirst();
	}

	List<ActivityResponse> toResponses(List<Activity> activities) {
		Map<Long, ReminderRule> ruleByActivity = rules
			.findByActivityIdIn(activities.stream().map(Activity::getId).toList())
			.stream()
			.collect(Collectors.toMap(ReminderRule::getActivityId, Function.identity()));
		Map<Long, String> names = users.findAllById(activities.stream()
			.flatMap(a -> Stream.of(a.getStartedBy(), a.getEndedBy()))
			.filter(Objects::nonNull)
			.collect(Collectors.toSet())).stream().collect(Collectors.toMap(User::getId, User::getName));
		Instant now = clock.instant();
		return activities.stream().map(a -> map(a, ruleByActivity.get(a.getId()), names, now)).toList();
	}

	private static ActivityResponse map(Activity a, ReminderRule rule, Map<Long, String> names, Instant now) {
		// The sweep runs every few seconds, so a finished snooze may still be stored as SNOOZED.
		boolean awake = a.getStatus() == ActivityStatus.SNOOZED && !now.isBefore(a.getSnoozedUntil());
		return new ActivityResponse(a.getId(), a.getClientId(), a.getHouseholdId(), a.getTemplateId(), a.getTitle(),
				a.getPriority(), awake ? ActivityStatus.ACTIVE : a.getStatus(), person(a.getStartedBy(), names),
				a.getStartedAt(), rule.getFirstIntervalMin(), a.getFirstReminderAt(), rule.getRepeatOffsets(),
				awake ? null : a.getSnoozedUntil(), a.getExpiresAt(), a.getEndedAt(), person(a.getEndedBy(), names),
				a.getScheduleVersion());
	}

	private static ActivityResponse.Person person(Long id, Map<Long, String> names) {
		return id == null ? null : new ActivityResponse.Person(id, names.get(id));
	}

}
