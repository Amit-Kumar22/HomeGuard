package com.homeguard.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.web.servlet.ResultActions;

import com.homeguard.ApiTest;

class AuthApiTests extends ApiTest {

	@Autowired
	JavaMailSender mail;

	@Test
	void registersFirstAccountAndHashesPassword() throws Exception {
		Account amit = firstAccount("Amit");
		get("/users/me", amit).andExpect(status().isOk()).andExpect(jsonPath("$.data.email").value("amit@example.com"));
		assertThat(jdbc.queryForObject("SELECT password_hash FROM users", String.class)).startsWith("$2")
			.doesNotContain(PASSWORD);
		assertThat(jdbc.queryForObject("SELECT token_hash FROM refresh_tokens", String.class))
			.isNotEqualTo(amit.refreshToken());
	}

	@Test
	void setupCodeWorksOnlyOnceAndWrongCodesAreRefused() throws Exception {
		post("/auth/register", null, registration("Stranger", "guess")).andExpect(status().isNotFound());
		firstAccount("Amit");
		post("/auth/register", null, registration("Second", "test-setup-code")).andExpect(status().isNotFound());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(1);
	}

	@Test
	void validatesRegistration() throws Exception {
		Map<String, Object> body = new HashMap<>(registration("Amit", "test-setup-code"));
		body.remove("email");
		body.put("password", "short");
		body.put("timezone", "Mars/Base");
		post("/auth/register", null, body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.fieldErrors[*].field")
				.value(org.hamcrest.Matchers.containsInAnyOrder("password", "timezone", "contactGiven")));
	}

	@Test
	void logsInByEmailOrMobileInAnyCommonForm() throws Exception {
		Map<String, Object> body = new HashMap<>(registration("Amit", "test-setup-code"));
		body.put("mobile", "98765 43210");
		post("/auth/register", null, body).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.user.mobile").value("+919876543210"));
		for (String identifier : new String[] { " AMIT@example.com", "9876543210", "+91 98765-43210" }) {
			login(identifier, PASSWORD).andExpect(status().isOk());
		}
	}

	@Test
	void wrongPasswordAndUnknownUserLookTheSame() throws Exception {
		firstAccount("Amit");
		String wrong = read(login("amit@example.com", "not the password").andExpect(status().isUnauthorized()),
				"$.message");
		String unknown = read(login("ghost@example.com", "not the password").andExpect(status().isUnauthorized()),
				"$.message");
		assertThat(wrong).isEqualTo(unknown);
	}

	@Test
	void limitsLoginAttempts() throws Exception {
		for (int i = 0; i < 10; i++) {
			login("ghost@example.com", "x").andExpect(status().isUnauthorized());
		}
		login("ghost@example.com", "x").andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.code").value("RATE_LIMITED"));
	}

	@Test
	void refreshRotatesAndLateReuseEndsTheSession() throws Exception {
		Account amit = firstAccount("Amit");
		String second = read(refresh(amit.refreshToken()).andExpect(status().isOk()), "$.data.refreshToken");
		clock.advance(Duration.ofMinutes(2));
		refresh(amit.refreshToken()).andExpect(status().isUnauthorized());
		refresh(second).andExpect(status().isUnauthorized());
	}

	@Test
	void refreshCanBeRetriedAfterALostReply() throws Exception {
		Account amit = firstAccount("Amit");
		refresh(amit.refreshToken()).andExpect(status().isOk());
		String retried = read(refresh(amit.refreshToken()).andExpect(status().isOk()), "$.data.refreshToken");
		refresh(retried).andExpect(status().isOk());
	}

	@Test
	void refreshTokenExpires() throws Exception {
		Account amit = firstAccount("Amit");
		clock.advance(Duration.ofDays(31));
		refresh(amit.refreshToken()).andExpect(status().isUnauthorized());
	}

	@Test
	void logoutEndsTheSessionEvenWithinTheRetryWindow() throws Exception {
		Account amit = firstAccount("Amit");
		String second = read(refresh(amit.refreshToken()), "$.data.refreshToken");
		post("/auth/logout", amit, Map.of("refreshToken", second)).andExpect(status().isNoContent());
		refresh(second).andExpect(status().isUnauthorized());
		refresh(amit.refreshToken()).andExpect(status().isUnauthorized());
	}

	@Test
	void resetsPasswordWithEmailedCodeOnce() throws Exception {
		Account amit = firstAccount("Amit");
		String code = requestCode();
		reset(code, "a brand new password").andExpect(status().isNoContent());
		login("amit@example.com", PASSWORD).andExpect(status().isUnauthorized());
		login("amit@example.com", "a brand new password").andExpect(status().isOk());
		refresh(amit.refreshToken()).andExpect(status().isUnauthorized());
		reset(code, "another new password").andExpect(status().isBadRequest());
	}

	@Test
	void resetCodeLocksAfterFiveWrongGuesses() throws Exception {
		firstAccount("Amit");
		String code = requestCode();
		String wrong = code.equals("000000") ? "111111" : "000000";
		for (int i = 0; i < 5; i++) {
			reset(wrong, "a brand new password").andExpect(status().isBadRequest());
		}
		reset(code, "a brand new password").andExpect(status().isBadRequest());
	}

	@Test
	void resetRequestForUnknownEmailLooksNormalButSendsNothing() throws Exception {
		post("/auth/password-reset/request", null, Map.of("email", "ghost@example.com"))
			.andExpect(status().isAccepted());
		verify(mail, after(300).never()).send(any(SimpleMailMessage.class));
	}

	private String requestCode() throws Exception {
		post("/auth/password-reset/request", null, Map.of("email", "amit@example.com"))
			.andExpect(status().isAccepted());
		ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mail, timeout(3000)).send(sent.capture());
		assertThat(sent.getValue().getTo()).containsExactly("amit@example.com");
		Matcher code = Pattern.compile("\\d{6}").matcher(sent.getValue().getText());
		assertThat(code.find()).isTrue();
		return code.group();
	}

	private ResultActions reset(String code, String password) throws Exception {
		return post("/auth/password-reset", null,
				Map.of("email", "amit@example.com", "resetCode", code, "newPassword", password));
	}

	private ResultActions login(String identifier, String password) throws Exception {
		return post("/auth/login", null, Map.of("identifier", identifier, "password", password));
	}

	private ResultActions refresh(String token) throws Exception {
		return post("/auth/refresh", null, Map.of("refreshToken", token));
	}

}
