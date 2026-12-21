package com.homeguard.users;

import java.util.Locale;
import java.util.regex.Pattern;

/** Stores each email and mobile number in one form, so the same contact cannot register twice. */
public final class ContactNormalizer {

	private static final Pattern INDIAN_MOBILE = Pattern.compile("[6-9]\\d{9}");

	private static final Pattern E164 = Pattern.compile("\\+[1-9]\\d{7,14}");

	private ContactNormalizer() {
	}

	public static String email(String value) {
		return value == null || value.isBlank() ? null : value.strip().toLowerCase(Locale.ROOT);
	}

	/** Returns null for blank input, and also for input that is not a mobile number. */
	public static String mobile(String value) {
		if (value == null) {
			return null;
		}
		String compact = value.replaceAll("[\\s()-]", "");
		if (INDIAN_MOBILE.matcher(compact).matches()) {
			return "+91" + compact;
		}
		return E164.matcher(compact).matches() ? compact : null;
	}

}
