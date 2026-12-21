package com.homeguard.notifications;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NotificationDeviceRepository extends JpaRepository<NotificationDevice, Long> {

	Optional<NotificationDevice> findByInstallationId(String installationId);

	Optional<NotificationDevice> findByInstallationIdAndUserId(String installationId, Long userId);

	/** A reinstalled app can get a new installation id but the same push token. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			update NotificationDevice d set d.active = false, d.fcmToken = null
			where d.fcmToken = :fcmToken and d.installationId <> :installationId""")
	void releaseToken(String fcmToken, String installationId);

}
