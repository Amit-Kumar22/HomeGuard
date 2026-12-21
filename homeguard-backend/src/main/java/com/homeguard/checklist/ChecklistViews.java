package com.homeguard.checklist;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

final class ChecklistViews {

	private ChecklistViews() {
	}

	record Item(Long id, String text, boolean custom) {
	}

	/** openSessionId lets the app continue an unfinished session. */
	record ChecklistView(Long id, ChecklistType type, String title, boolean custom, List<Item> items,
			Long openSessionId) {
	}

	record Response(Long id, String text, boolean checked, String checkedBy, Instant checkedAt) {
	}

	record SessionView(Long id, Long checklistId, ChecklistType type, String title, SessionStatus status,
			String startedBy, Instant startedAt, Instant completedAt, int completionPercent, List<Response> responses) {
	}

	record VacationView(Long id, LocalDate departureDate, LocalDate returnDate, VacationStatus status,
			Instant confirmedAt, SessionView session) {
	}

}
