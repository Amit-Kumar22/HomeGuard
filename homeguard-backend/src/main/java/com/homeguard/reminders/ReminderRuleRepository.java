package com.homeguard.reminders;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReminderRuleRepository extends JpaRepository<ReminderRule, Long> {

	Optional<ReminderRule> findByActivityId(Long activityId);

	List<ReminderRule> findByActivityIdIn(Collection<Long> activityIds);

}
