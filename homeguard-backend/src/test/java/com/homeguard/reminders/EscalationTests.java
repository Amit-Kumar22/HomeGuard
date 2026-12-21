package com.homeguard.reminders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.homeguard.ApiTest;
import com.homeguard.notifications.PushSender;
import com.homeguard.notifications.PushSender.Outcome;
import com.homeguard.notifications.PushSender.Result;

class EscalationTests extends ApiTest {

	/** First reminder after 5 minutes plus the default 10-minute delay. */
	private static final Duration DUE = Duration.ofMinutes(15).plusSeconds(1);

	@Autowired
	EscalationJob job;

	@Autowired
	PushSender push;

	Account amit;

	Account priya;

	long home;

	long activity;

	@BeforeEach
	void startedActivity() throws Exception {
		when(push.isEnabled()).thenReturn(true);
		result(Result.SENT);
		amit = firstAccount("Amit");
		home = createHousehold(amit, "Our home");
		priya = joinAs("Priya", amit, home, "MEMBER");
		String amitPhone = phone(amit, "amit-phone");
		phone(priya, "priya-phone");
		activity = readId(post("/activities/start", amit,
				Map.of("clientId", UUID.randomUUID().toString(), "householdId", home, "title", "Milk", "intervalMin", 5,
						"startedAt", clock.instant().toString(), "installationId", amitPhone)),
				"$.data.id");
	}

	@Test
	void alertsFamilyOnceAfterTheDelayWithCarefulWords() throws Exception {
		clock.advance(Duration.ofMinutes(14));
		job.run();
		verifyAlerts(0);
		clock.advance(Duration.ofMinutes(2));
		job.run();
		job.run();
		verifyAlerts(1);
		verify(push).alert(eq("priya-phone"), any(),
				eq("An activity reminder started by Amit is still awaiting confirmation. Please contact Amit and check the situation."),
				any(), any());
		assertThat(statuses()).containsExactly("SENT");
	}

	@Test
	void staysQuietAfterCompletionOrSnooze() throws Exception {
		post("/activities/" + activity + "/snooze", amit, Map.of("minutes", 20));
		clock.advance(DUE);
		job.run();
		verifyAlerts(0);
		post("/activities/" + activity + "/complete", amit, null);
		clock.advance(Duration.ofHours(1));
		job.run();
		verifyAlerts(0);
	}

	@Test
	void completionStopsAnAlertThatIsWaitingForARetry() throws Exception {
		result(Result.RETRY);
		clock.advance(DUE);
		job.run();
		assertThat(statuses()).containsExactly("PENDING");
		post("/activities/" + activity + "/complete", priya, null);
		clock.advance(Duration.ofMinutes(1));
		job.run();
		verifyAlerts(1);
		assertThat(statuses()).containsExactly("SKIPPED");
	}

	@Test
	void givesUpAfterFourAttempts() throws Exception {
		result(Result.RETRY);
		clock.advance(DUE);
		for (int i = 0; i < 6; i++) {
			job.run();
			clock.advance(Duration.ofMinutes(3));
		}
		verifyAlerts(4);
		assertThat(statuses()).containsExactly("FAILED");
	}

	@Test
	void forgetsPhonesThatUninstalledTheApp() throws Exception {
		result(Result.DEVICE_GONE);
		clock.advance(DUE);
		job.run();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_devices WHERE active AND user_id = ?",
				Integer.class, priya.id()))
			.isZero();
	}

	@Test
	void respectsMembersWhoTurnedAlertsOffAndFormerMembers() throws Exception {
		Account ravi = joinAs("Ravi", amit, home, "MEMBER");
		phone(ravi, "ravi-phone");
		put("/notification-preferences", priya, Map.of("householdId", home, "receiveEscalations", false,
				"escalateMyActivities", true, "delayMin", 10));
		delete("/households/" + home + "/members/" + ravi.id(), amit);
		clock.advance(DUE);
		job.run();
		verifyAlerts(0);
	}

	@Test
	void anAnswerFromSomeoneElseAsksTheRingingPhoneToSync() throws Exception {
		post("/activities/" + activity + "/complete", priya, null);
		verify(push, timeout(3000)).sync(eq("amit-phone"), any());
		verify(push, never()).sync(contains("priya"), any());
	}

	private String phone(Account account, String token) throws Exception {
		String installation = UUID.randomUUID().toString();
		post("/devices/register", account, Map.of("installationId", installation, "fcmToken", token));
		return installation;
	}

	private void result(Result result) {
		when(push.alert(any(), any(), any(), any(), any())).thenReturn(new Outcome(result, "id", "reason"));
	}

	private void verifyAlerts(int count) {
		verify(push, times(count)).alert(any(), any(), any(), any(), any());
	}

	private List<String> statuses() {
		return jdbc.queryForList("SELECT status FROM reminder_deliveries", String.class);
	}

}
