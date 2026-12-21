package com.homeguard.notifications;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.Notification;

@Component
class FirebasePushSender implements PushSender {

	private static final Logger log = LoggerFactory.getLogger(FirebasePushSender.class);

	/** Must match the channel created by the app. */
	private static final String CHANNEL = "family-alerts";

	private static final long TIME_TO_LIVE_MS = 30 * 60 * 1000L;

	private final FirebaseMessaging messaging;

	FirebasePushSender(@Value("${homeguard.firebase.credentials}") String credentials) throws IOException {
		if (credentials.isBlank()) {
			log.warn("FIREBASE_CREDENTIALS is not set. Family alerts are off");
			messaging = null;
			return;
		}
		try (InputStream key = Files.newInputStream(Path.of(credentials))) {
			FirebaseOptions options = FirebaseOptions.builder()
				.setCredentials(GoogleCredentials.fromStream(key))
				.setConnectTimeout(5000)
				.setReadTimeout(10000)
				.build();
			messaging = FirebaseMessaging.getInstance(FirebaseApp.initializeApp(options, "homeguard"));
		}
	}

	@Override
	public boolean isEnabled() {
		return messaging != null;
	}

	@Override
	public Outcome alert(String deviceToken, String title, String body, String tag, Map<String, String> data) {
		Message message = Message.builder()
			.setToken(deviceToken)
			.setNotification(Notification.builder().setTitle(title).setBody(body).build())
			.putAllData(data)
			.setAndroidConfig(AndroidConfig.builder()
				.setPriority(AndroidConfig.Priority.HIGH)
				.setTtl(TIME_TO_LIVE_MS)
				.setNotification(AndroidNotification.builder().setChannelId(CHANNEL).setTag(tag).build())
				.build())
			.build();
		try {
			return new Outcome(Result.SENT, messaging.send(message), null);
		}
		catch (FirebaseMessagingException ex) {
			MessagingErrorCode code = ex.getMessagingErrorCode();
			Result result = code == MessagingErrorCode.UNREGISTERED ? Result.DEVICE_GONE
					: code == MessagingErrorCode.INVALID_ARGUMENT || code == MessagingErrorCode.SENDER_ID_MISMATCH
							? Result.REJECTED : Result.RETRY;
			return new Outcome(result, null, code + ": " + ex.getMessage());
		}
	}

	@Override
	public void sync(String deviceToken, Map<String, String> data) {
		Message message = Message.builder()
			.setToken(deviceToken)
			.putAllData(data)
			.setAndroidConfig(AndroidConfig.builder()
				.setPriority(AndroidConfig.Priority.HIGH)
				.setTtl(TIME_TO_LIVE_MS)
				.build())
			.build();
		try {
			messaging.send(message);
		}
		catch (FirebaseMessagingException ex) {
			// The phone also syncs whenever the app opens, so this is not retried.
			log.info("Sync push was not accepted: {}", ex.getMessagingErrorCode());
		}
	}

}
