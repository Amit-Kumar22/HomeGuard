package com.homeguard.checklist;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.homeguard.ApiTest;

class ChecklistApiTests extends ApiTest {

	Account amit;

	long home;

	long night;

	@BeforeEach
	void household() throws Exception {
		amit = firstAccount("Amit");
		home = createHousehold(amit, "Our home");
		night = jdbc.queryForObject("SELECT id FROM checklists WHERE type = 'NIGHT' AND household_id IS NULL",
				Long.class);
	}

	@Test
	void sessionStartsUncheckedAndTracksProgress() throws Exception {
		ResultActions session = startNight();
		session.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.completionPercent").value(0))
			.andExpect(jsonPath("$.data.responses.length()").value(11))
			.andExpect(jsonPath("$.data.responses[*].checked").value(everyItem(is(false))));
		long first = readId(session, "$.data.responses[0].id");
		mark(first, true, amit).andExpect(jsonPath("$.data.completionPercent").value(9))
			.andExpect(jsonPath("$.data.responses[0].checkedBy").value("Amit"));
		mark(first, false, amit).andExpect(jsonPath("$.data.completionPercent").value(0))
			.andExpect(jsonPath("$.data.responses[0].checkedBy").isEmpty());
	}

	@Test
	void unfinishedSessionCanBeReopenedAndFinishedOneIsFixed() throws Exception {
		ResultActions session = startNight();
		long id = readId(session, "$.data.id");
		get("/checklists?householdId=" + home, amit)
			.andExpect(jsonPath("$.data[?(@.type == 'NIGHT')].openSessionId").value((int) id));
		post("/checklist-sessions/" + id + "/complete", amit, null)
			.andExpect(jsonPath("$.data.status").value("COMPLETED"))
			.andExpect(jsonPath("$.data.completionPercent").value(0));
		mark(readId(session, "$.data.responses[0].id"), true, amit).andExpect(status().isConflict());
		get("/checklist-sessions?householdId=" + home, amit).andExpect(jsonPath("$.data.totalItems").value(1));
	}

	@Test
	void customItemsBelongToOneHouseholdAndHistoryKeepsThem() throws Exception {
		long item = readId(post("/checklists/" + night + "/items", amit,
				Map.of("householdId", home, "text", "Feed the dog"))
			.andExpect(status().isCreated()), "$.data.id");
		long session = readId(startNight().andExpect(jsonPath("$.data.responses.length()").value(12)), "$.data.id");
		long other = createHousehold(amit, "Another home");
		get("/checklists?householdId=" + other, amit).andExpect(jsonPath("$.data[0].items.length()").value(11));

		delete("/checklist-items/" + item, amit).andExpect(status().isNoContent());
		startNight().andExpect(jsonPath("$.data.responses.length()").value(11));
		get("/checklist-sessions/" + session, amit)
			.andExpect(jsonPath("$.data.responses[11].text").value("Feed the dog"));
	}

	@Test
	void builtInItemsCannotBeRemoved() throws Exception {
		long builtIn = jdbc.queryForObject("SELECT MIN(id) FROM checklist_items", Long.class);
		delete("/checklist-items/" + builtIn, amit).andExpect(status().isNotFound());
	}

	@Test
	void createsOwnChecklist() throws Exception {
		post("/checklists", amit, Map.of("householdId", home, "title", "Puja", "items", List.of("Put out the diya")))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.type").value("CUSTOM"));
		post("/checklists", amit, Map.of("householdId", home, "title", "Empty", "items", List.of()))
			.andExpect(status().isBadRequest());
	}

	@Test
	void vacationRunsFromPlanToEnd() throws Exception {
		LocalDate today = LocalDate.now();
		vacation(today.plusDays(5), today.plusDays(2)).andExpect(status().isConflict());
		vacation(today.minusDays(3), today.plusDays(2)).andExpect(status().isConflict());
		get("/vacations/current?householdId=" + home, amit).andExpect(jsonPath("$.data").isEmpty());

		long id = readId(vacation(today.plusDays(1), today.plusDays(4)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.session.responses.length()").value(8)), "$.data.id");
		vacation(today.plusDays(1), today.plusDays(4)).andExpect(status().isConflict());
		post("/vacations/" + id + "/confirm", amit, null).andExpect(jsonPath("$.data.status").value("CONFIRMED"))
			.andExpect(jsonPath("$.data.session.status").value("COMPLETED"));
		post("/vacations/" + id + "/end", amit, null).andExpect(jsonPath("$.data.status").value("ENDED"));
		post("/vacations/" + id + "/confirm", amit, null).andExpect(status().isConflict());
		get("/vacations/current?householdId=" + home, amit).andExpect(jsonPath("$.data").isEmpty());
	}

	@Test
	void outsidersSeeNothing() throws Exception {
		ResultActions session = startNight();
		long id = readId(session, "$.data.id");
		LocalDate today = LocalDate.now();
		long vacation = readId(vacation(today.plusDays(1), today.plusDays(2)), "$.data.id");
		long own = readId(
				post("/checklists", amit, Map.of("householdId", home, "title", "Puja", "items", List.of("Diya"))),
				"$.data.id");
		long item = jdbc.queryForObject("SELECT id FROM checklist_items WHERE checklist_id = ?", Long.class, own);
		long elsewhere = createHousehold(amit, "Another home");
		Account outsider = joinAs("Outsider", amit, elsewhere, "MEMBER");

		get("/checklists?householdId=" + home, outsider).andExpect(status().isNotFound());
		get("/checklist-sessions?householdId=" + home, outsider).andExpect(status().isNotFound());
		get("/checklist-sessions/" + id, outsider).andExpect(status().isNotFound());
		get("/vacations/current?householdId=" + home, outsider).andExpect(status().isNotFound());
		mark(readId(session, "$.data.responses[0].id"), true, outsider).andExpect(status().isNotFound());
		delete("/checklist-items/" + item, outsider).andExpect(status().isNotFound());
		for (String path : new String[] { "/checklist-sessions/" + id + "/complete",
				"/vacations/" + vacation + "/confirm", "/vacations/" + vacation + "/end" }) {
			post(path, outsider, null).andExpect(status().isNotFound());
		}
		// Another household's checklist stays closed even when used with one's own household.
		post("/checklists/" + own + "/sessions", outsider, Map.of("householdId", elsewhere))
			.andExpect(status().isNotFound());
		post("/checklists/" + own + "/items", outsider, Map.of("householdId", elsewhere, "text", "x"))
			.andExpect(status().isNotFound());
	}

	private ResultActions startNight() throws Exception {
		return post("/checklists/" + night + "/sessions", amit, Map.of("householdId", home));
	}

	private ResultActions mark(long response, boolean checked, Account as) throws Exception {
		return put("/checklist-responses/" + response, as, Map.of("checked", checked));
	}

	private ResultActions vacation(LocalDate from, LocalDate to) throws Exception {
		return post("/vacations", amit,
				Map.of("householdId", home, "departureDate", from.toString(), "returnDate", to.toString()));
	}

}
