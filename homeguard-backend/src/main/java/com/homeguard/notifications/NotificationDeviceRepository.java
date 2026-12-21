package com.homeguard.notifications;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NotificationDeviceRepository extends JpaRepository<NotificationDevice, Long> {

	Optional<NotificationDevice> findByInstallationId(String installationId);

	Optional<NotificationDevice> findByInstallationIdAndUserId(String installationId, Long userId);

	/** Phones of the other members, except those who turned family alerts off. */
	@Query("""
			select d from NotificationDevice d join HouseholdMember m on m.user.id = d.userId
			where m.household.id = :householdId and d.userId <> :starterId
			and d.active = true and d.fcmToken is not null
			and not exists (select 1 from NotificationPreference p where p.householdId = :householdId
				and p.userId = d.userId and p.receiveEscalations = false)""")
	List<NotificationDevice> findForEscalation(Long householdId, Long starterId);

	/** A reinstalled app can get a new installation id but the same push token. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			update NotificationDevice d set d.active = false, d.fcmToken = null
			where d.fcmToken = :fcmToken and d.installationId <> :installationId""")
	void releaseToken(String fcmToken, String installationId);

}
