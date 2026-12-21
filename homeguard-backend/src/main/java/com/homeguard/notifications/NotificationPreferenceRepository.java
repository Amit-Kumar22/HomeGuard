package com.homeguard.notifications;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, Long> {

	Optional<NotificationPreference> findByHouseholdIdAndUserId(Long householdId, Long userId);

	List<NotificationPreference> findByHouseholdId(Long householdId);

}
