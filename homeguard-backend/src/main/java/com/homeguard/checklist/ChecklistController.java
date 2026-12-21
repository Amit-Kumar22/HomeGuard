package com.homeguard.checklist;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.homeguard.checklist.ChecklistViews.ChecklistView;
import com.homeguard.checklist.ChecklistViews.Item;
import com.homeguard.checklist.ChecklistViews.SessionView;
import com.homeguard.checklist.ChecklistViews.VacationView;
import com.homeguard.common.api.ApiResponse;
import com.homeguard.common.api.PageResponse;
import com.homeguard.common.web.CurrentUserId;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1")
class ChecklistController {

	record CreateChecklistRequest(@NotNull Long householdId, @NotBlank @Size(max = 80) String title,
			@NotEmpty @Size(max = 40) List<@NotBlank @Size(max = 200) String> items) {
	}

	record AddItemRequest(@NotNull Long householdId, @NotBlank @Size(max = 200) String text) {
	}

	record StartSessionRequest(@NotNull Long householdId) {
	}

	record MarkRequest(@NotNull Boolean checked) {
	}

	record StartVacationRequest(@NotNull Long householdId, @NotNull LocalDate departureDate,
			@NotNull LocalDate returnDate) {
	}

	private final ChecklistService checklists;

	private final ChecklistSessionService sessions;

	private final VacationService vacations;

	ChecklistController(ChecklistService checklists, ChecklistSessionService sessions, VacationService vacations) {
		this.checklists = checklists;
		this.sessions = sessions;
		this.vacations = vacations;
	}

	@GetMapping("/checklists")
	ApiResponse<List<ChecklistView>> list(@CurrentUserId Long userId, @RequestParam Long householdId) {
		return ApiResponse.of(checklists.list(householdId, userId));
	}

	@PostMapping("/checklists")
	@ResponseStatus(HttpStatus.CREATED)
	ApiResponse<ChecklistView> create(@CurrentUserId Long userId, @Valid @RequestBody CreateChecklistRequest request) {
		return ApiResponse
			.of(checklists.create(request.householdId(), request.title().strip(), request.items(), userId));
	}

	@PostMapping("/checklists/{id}/items")
	@ResponseStatus(HttpStatus.CREATED)
	ApiResponse<Item> addItem(@CurrentUserId Long userId, @PathVariable Long id,
			@Valid @RequestBody AddItemRequest request) {
		return ApiResponse.of(checklists.addItem(id, request.householdId(), request.text().strip(), userId));
	}

	@DeleteMapping("/checklist-items/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void removeItem(@CurrentUserId Long userId, @PathVariable Long id) {
		checklists.removeItem(id, userId);
	}

	@PostMapping("/checklists/{id}/sessions")
	@ResponseStatus(HttpStatus.CREATED)
	ApiResponse<SessionView> start(@CurrentUserId Long userId, @PathVariable Long id,
			@Valid @RequestBody StartSessionRequest request) {
		return ApiResponse.of(sessions.start(id, request.householdId(), userId));
	}

	@GetMapping("/checklist-sessions")
	ApiResponse<PageResponse<SessionView>> history(@CurrentUserId Long userId, @RequestParam Long householdId,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.of(sessions.history(householdId, page, size, userId));
	}

	@GetMapping("/checklist-sessions/{id}")
	ApiResponse<SessionView> session(@CurrentUserId Long userId, @PathVariable Long id) {
		return ApiResponse.of(sessions.get(id, userId));
	}

	@PutMapping("/checklist-responses/{id}")
	ApiResponse<SessionView> mark(@CurrentUserId Long userId, @PathVariable Long id,
			@Valid @RequestBody MarkRequest request) {
		return ApiResponse.of(sessions.mark(id, request.checked(), userId));
	}

	@PostMapping("/checklist-sessions/{id}/complete")
	ApiResponse<SessionView> complete(@CurrentUserId Long userId, @PathVariable Long id) {
		return ApiResponse.of(sessions.complete(id, userId));
	}

	@PostMapping("/vacations")
	@ResponseStatus(HttpStatus.CREATED)
	ApiResponse<VacationView> startVacation(@CurrentUserId Long userId,
			@Valid @RequestBody StartVacationRequest request) {
		return ApiResponse.of(vacations.start(request.householdId(), request.departureDate(), request.returnDate(),
				userId));
	}

	@GetMapping("/vacations/current")
	ApiResponse<VacationView> currentVacation(@CurrentUserId Long userId, @RequestParam Long householdId) {
		return ApiResponse.of(vacations.current(householdId, userId));
	}

	@PostMapping("/vacations/{id}/confirm")
	ApiResponse<VacationView> confirmVacation(@CurrentUserId Long userId, @PathVariable Long id) {
		return ApiResponse.of(vacations.confirm(id, userId));
	}

	@PostMapping("/vacations/{id}/end")
	ApiResponse<VacationView> endVacation(@CurrentUserId Long userId, @PathVariable Long id) {
		return ApiResponse.of(vacations.end(id, userId));
	}

}
