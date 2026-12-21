package com.homeguard.auth;

import com.homeguard.users.ContactNormalizer;
import com.homeguard.users.ValidTimezone;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

final class AuthRequests {

	private AuthRequests() {
	}

	record Register(@NotBlank @Size(max = 80) String name, @Email @Size(max = 254) String email, String mobile,
			@NotNull @Size(min = 10, max = 72) String password, @NotBlank @Size(max = 64) String accessCode,
			@NotNull @ValidTimezone String timezone) {

		@AssertTrue(message = "enter an email address or a mobile number")
		boolean isContactGiven() {
			return ContactNormalizer.email(email) != null || (mobile != null && !mobile.isBlank());
		}

		@AssertTrue(message = "enter a valid mobile number, for example 9876543210 or +919876543210")
		boolean isMobileValid() {
			return mobile == null || mobile.isBlank() || ContactNormalizer.mobile(mobile) != null;
		}

		@AssertTrue(message = "is too long")
		boolean isPasswordWithinLimit() {
			return fitsBcrypt(password);
		}

	}

	record Login(@NotBlank @Size(max = 254) String identifier, @NotNull @Size(max = 72) String password) {
	}

	record Refresh(@NotBlank @Size(max = 200) String refreshToken) {
	}

	record ResetRequest(@NotBlank @Email @Size(max = 254) String email) {
	}

	record Reset(@NotBlank @Email @Size(max = 254) String email,
			@NotNull @Pattern(regexp = "\\d{6}", message = "must be the 6-digit code") String resetCode,
			@NotNull @Size(min = 10, max = 72) String newPassword) {

		@AssertTrue(message = "is too long")
		boolean isNewPasswordWithinLimit() {
			return fitsBcrypt(newPassword);
		}

	}

	/** BCrypt reads at most 72 bytes, and non-English letters take several bytes each. */
	private static boolean fitsBcrypt(String password) {
		return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
	}

}
