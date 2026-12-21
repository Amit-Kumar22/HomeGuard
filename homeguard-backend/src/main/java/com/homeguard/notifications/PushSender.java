package com.homeguard.notifications;

import java.util.Map;

/** Sends messages to a phone through Firebase. */
public interface PushSender {

	enum Result {

		SENT, RETRY, DEVICE_GONE, REJECTED

	}

	record Outcome(Result result, String messageId, String error) {
	}

	boolean isEnabled();

	/** A visible alert. A later alert with the same tag replaces it, so a resend is never shown twice. */
	Outcome alert(String deviceToken, String title, String body, String tag, Map<String, String> data);

	/** An invisible message that asks the app to sync. Android may delay or drop it. */
	void sync(String deviceToken, Map<String, String> data);

}
