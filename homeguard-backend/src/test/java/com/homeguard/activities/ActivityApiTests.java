package com.homeguard.activities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.homeguard.ApiTest;

class ActivityApiTests extends ApiTest {

	@Autowired
	ActivitySweeper sweeper;

	Account amit;

	Account priya;

	long home;

	@BeforeEach
	void household() throws Exception {
		amit = firstAccount("Amit");
		home = createHousehold(amit, "Our home");
		priya = joinAs("Priya", amit, home, "MEMBER");
	}

	@Test
	void listsEightBuiltInTemplates() throws Exception {
		get("/activity-templates?householdId=" + home, priya).andExpect(jsonPath("$.data.length()").value(8))
			.andExpect(jsonPath("$.data[0].title").value("Milk on Gas"))
			.andExpect(jsonPath("$.data[0].defaultIntervalMin").value(5));
	}

	@Test
	void startUsesTemplateDefaultsAndPlansFiniteReminders() throws Exception {
		Instant startedAt = clock.instant().minusSeconds(5);
		ResultActions started = start(UUID.randomUUID(), Map.of("startedAt", startedAt.toString()));
		started.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("ACTIVE"))
			.andExpect(jsonPath("$.data.title").value("Milk on Gas"))
			.andExpect(jsonPath("$.data.priority").value("HIGH"))
			.andExpect(jsonPath("$.data.startedBy.name").value("Amit"))
			.andExpect(jsonPath("$.data.reminderOffsetsMin.length()").value(10));
		assertThat(instant(started, "firstReminderAt")).isEqualTo(startedAt.plus(Duration.ofMinutes(5)));
		get("/activities/active?householdId=" + home, priya).andExpect(jsonPath("$.data.length()").value(1));
	}

	@Test
	void customActivityNeedsATitle() throws Exception {
		Map<String, Object> body = new HashMap<>(Map.of("clientId", UUID.randomUUID().toString(), "householdId", home,
				"startedAt", clock.instant().toString()));
		post("/activities/start", amit, body).andExpect(status().isBadRequest());
		body.put("title", "Soak dal");
		body.put("intervalMin", 90);
		post("/activities/start", amit, body).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.intervalMin").value(90))
			.andExpect(jsonPath("$.data.priority").value("NORMAL"));
	}

	@Test
	void repeatedStartReturnsTheSameActivity() throws Exception {
		UUID clientId = UUID.randomUUID();
		long first = readId(start(clientId, Map.of()), "$.data.id");
		assertThat(readId(start(clientId, Map.of()), "$.data.id")).isEqualTo(first);
		Map<String, Object> body = Map.of("clientId", clientId.toString(), "householdId", home, "templateId", 1,
				"startedAt", clock.instant().toString());
		post("/activities/start", priya, body).andExpect(status().isConflict());
	}

	@Test
	void snoozeKeepsTheActivityOpenAndStartsANewBatch() throws Exception {
		long id = started();
		Instant at = clock.instant().minusSeconds(1);
		Map<String, Object> body = Map.of("minutes", 10, "occurredAt", at.toString());
		ResultActions snoozed = post("/activities/" + id + "/snooze", amit, body);
		snoozed.andExpect(jsonPath("$.data.status").value("SNOOZED"))
			.andExpect(jsonPath("$.data.scheduleVersion").value(2))
			.andExpect(jsonPath("$.data.endedAt").isEmpty());
		assertThat(instant(snoozed, "firstReminderAt")).isEqualTo(instant(snoozed, "snoozedUntil"));
		// The same request sent again must not add another batch.
		post("/activities/" + id + "/snooze", amit, body).andExpect(jsonPath("$.data.scheduleVersion").value(2));

		clock.advance(Duration.ofMinutes(11));
		get("/activities/" + id, amit).andExpect(jsonPath("$.data.status").value("ACTIVE"));
		sweeper.run();
		assertThat(storedStatus(id)).isEqualTo("ACTIVE");
	}

	@Test
	void anyMemberCanCompleteAndTheFirstOneIsRecorded() throws Exception {
		long id = started();
		act(id, "complete", priya).andExpect(jsonPath("$.data.status").value("COMPLETED"))
			.andExpect(jsonPath("$.data.endedBy.name").value("Priya"));
		act(id, "complete", amit).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.endedBy.name").value("Priya"));
		act(id, "cancel", amit).andExpect(status().isConflict());
		act(id, "extend", amit).andExpect(status().isConflict());
		post("/activities/" + id + "/snooze", amit, Map.of("minutes", 5)).andExpect(status().isConflict());
		assertThat(jdbc.queryForList("SELECT action FROM activity_audit_logs ORDER BY id", String.class))
			.containsExactly("START", "COMPLETE");
		assertThat(jdbc.queryForObject("SELECT escalate_at FROM activities WHERE id = ?", Instant.class, id))
			.isNull();
	}

	@Test
	void simultaneousCompleteAndCancelHaveOneWinner() throws Exception {
		long id = started();
		try (var pool = Executors.newFixedThreadPool(2)) {
			List<Callable<Integer>> calls = List.of(() -> statusOf(act(id, "complete", amit)),
					() -> statusOf(act(id, "cancel", priya)));
			var results = pool.invokeAll(calls);
			assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(200, 409);
		}
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM activity_audit_logs WHERE action <> 'START'",
				Integer.class))
			.isEqualTo(1);
	}

	@Test
	void expiresOnlyAfterTheBatchAndGraceAndMovesToHistory() throws Exception {
		long id = started();
		clock.advance(Duration.ofMinutes(109));
		sweeper.run();
		assertThat(storedStatus(id)).isEqualTo("ACTIVE");
		clock.advance(Duration.ofMinutes(2));
		sweeper.run();
		get("/activities/active?householdId=" + home, amit).andExpect(jsonPath("$.data").isEmpty());
		get("/activities/history?householdId=" + home, amit).andExpect(jsonPath("$.data.totalItems").value(1))
			.andExpect(jsonPath("$.data.items[0].status").value("EXPIRED"))
			.andExpect(jsonPath("$.data.items[0].endedBy").isEmpty());
	}

	@Test
	void doneTappedOfflineBeforeExpiryStillCounts() throws Exception {
		long id = started();
		Instant tapped = clock.instant().plus(Duration.ofMinutes(6));
		clock.advance(Duration.ofHours(5));
		sweeper.run();
		act(id, "complete", amit).andExpect(status().isConflict());
		post("/activities/" + id + "/complete", amit, Map.of("occurredAt", tapped.toString()))
			.andExpect(jsonPath("$.data.status").value("COMPLETED"));
	}

	@Test
	void extendAddsOneMoreBatch() throws Exception {
		long id = started();
		clock.advance(Duration.ofMinutes(100));
		act(id, "extend", amit).andExpect(jsonPath("$.data.scheduleVersion").value(2));
		clock.advance(Duration.ofMinutes(60));
		sweeper.run();
		assertThat(storedStatus(id)).isEqualTo("ACTIVE");
	}

	@Test
	void otherHouseholdsAreInvisible() throws Exception {
		long id = started();
		Account outsider = joinAs("Outsider", amit, createHousehold(amit, "Another home"), "MEMBER");
		get("/activities/active?householdId=" + home, outsider).andExpect(status().isNotFound());
		get("/activities/history?householdId=" + home, outsider).andExpect(status().isNotFound());
		get("/activity-templates?householdId=" + home, outsider).andExpect(status().isNotFound());
		get("/notification-preferences?householdId=" + home, outsider).andExpect(status().isNotFound());
		get("/activities/" + id, outsider).andExpect(status().isNotFound());
		for (String action : new String[] { "complete", "cancel", "extend" }) {
			act(id, action, outsider).andExpect(status().isNotFound());
		}
		post("/activities/" + id + "/snooze", outsider, Map.of("minutes", 5)).andExpect(status().isNotFound());
		post("/activities/start", outsider, Map.of("clientId", UUID.randomUUID().toString(), "householdId", home,
				"templateId", 1, "startedAt", clock.instant().toString()))
			.andExpect(status().isNotFound());
	}

	@Test
	void preferencesHaveDefaultsAndShapeNewActivities() throws Exception {
		get("/notification-preferences?householdId=" + home, amit)
			.andExpect(jsonPath("$.data.escalateMyActivities").value(true))
			.andExpect(jsonPath("$.data.delayMin").value(10));
		put("/notification-preferences", amit, Map.of("householdId", home, "receiveEscalations", true,
				"escalateMyActivities", false, "delayMin", 15))
			.andExpect(status().isOk());
		long id = started();
		assertThat(jdbc.queryForObject("SELECT escalate_at FROM activities WHERE id = ?", Instant.class, id))
			.isNull();
	}

	@Test
	void deviceMovesToTheLastPersonWhoSignedIn() throws Exception {
		String installation = UUID.randomUUID().toString();
		Map<String, Object> body = Map.of("installationId", installation, "fcmToken", "token-1");
		post("/devices/register", amit, body).andExpect(status().isNoContent());
		post("/devices/register", priya, body).andExpect(status().isNoContent());
		post("/devices/unregister", amit, Map.of("installationId", installation)).andExpect(status().isNoContent());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_devices WHERE active AND user_id = ?",
				Integer.class, priya.id()))
			.isEqualTo(1);
	}

	private long started() throws Exception {
		return readId(start(UUID.randomUUID(), Map.of()).andExpect(status().isCreated()), "$.data.id");
	}

	/** Amit starts "Milk on Gas". */
	private ResultActions start(UUID clientId, Map<String, Object> extra) throws Exception {
		long milk = jdbc.queryForObject("SELECT id FROM activity_templates WHERE code = 'MILK_ON_GAS'", Long.class);
		Map<String, Object> body = new HashMap<>(Map.of("clientId", clientId.toString(), "householdId", home,
				"templateId", milk, "startedAt", clock.instant().toString()));
		body.putAll(extra);
		return post("/activities/start", amit, body);
	}

	private ResultActions act(long id, String action, Account as) throws Exception {
		return post("/activities/" + id + "/" + action, as, null);
	}

	private String storedStatus(long id) {
		return jdbc.queryForObject("SELECT status FROM activities WHERE id = ?", String.class, id);
	}

	private static int statusOf(ResultActions result) {
		return result.andReturn().getResponse().getStatus();
	}

	private static Instant instant(ResultActions result, String field) throws Exception {
		return Instant.parse(read(result, "$.data." + field));
	}

}
