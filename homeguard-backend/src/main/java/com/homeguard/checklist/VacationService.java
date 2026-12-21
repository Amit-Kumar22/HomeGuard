package com.homeguard.checklist;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.checklist.ChecklistViews.VacationView;
import com.homeguard.common.error.ApiException;
import com.homeguard.household.HouseholdAccess;
import com.homeguard.users.UserRepository;

@Service
@Transactional
class VacationService {

	private final VacationPlanRepository vacations;

	private final ChecklistRepository checklists;

	private final ChecklistSessionService sessions;

	private final HouseholdAccess access;

	private final UserRepository users;

	private final Clock clock;

	VacationService(VacationPlanRepository vacations, ChecklistRepository checklists,
			ChecklistSessionService sessions, HouseholdAccess access, UserRepository users, Clock clock) {
		this.vacations = vacations;
		this.checklists = checklists;
		this.sessions = sessions;
		this.access = access;
		this.users = users;
		this.clock = clock;
	}

	public VacationView start(Long householdId, LocalDate departure, LocalDate returning, Long userId) {
		// Serialises starts, so two members cannot create two plans at once.
		access.lockHousehold(householdId, userId);
		if (returning.isBefore(departure)) {
			throw ApiException.conflict("The return date cannot be before the departure date");
		}
		ZoneId zone = ZoneId.of(users.findById(userId).orElseThrow().getTimezone());
		if (departure.isBefore(LocalDate.now(clock.withZone(zone)))) {
			throw ApiException.conflict("The departure date has already passed");
		}
		if (vacations.findCurrent(householdId).isPresent()) {
			throw ApiException.conflict("Vacation mode is already on");
		}
		Long checklistId = checklists.findFirstByTypeAndHouseholdIdIsNull(ChecklistType.VACATION)
			.orElseThrow()
			.getId();
		Long sessionId = sessions.start(checklistId, householdId, userId).id();
		return view(vacations.save(new VacationPlan(sessionId, departure, returning, VacationStatus.PREPARING)),
				userId);
	}

	/** Null when vacation mode is off. */
	@Transactional(readOnly = true)
	public VacationView current(Long householdId, Long userId) {
		access.requireMember(householdId, userId);
		return vacations.findCurrent(householdId).map(v -> view(v, userId)).orElse(null);
	}

	/** Allowed with unchecked items; the app shows them before asking for this. */
	public VacationView confirm(Long id, Long userId) {
		VacationPlan plan = find(id, userId);
		if (plan.getStatus() == VacationStatus.ENDED) {
			throw ApiException.conflict("This vacation has already ended");
		}
		if (plan.getStatus() == VacationStatus.PREPARING) {
			sessions.complete(plan.getSessionId(), userId);
			plan.confirm(clock.instant());
		}
		return view(plan, userId);
	}

	public VacationView end(Long id, Long userId) {
		VacationPlan plan = find(id, userId);
		if (plan.getStatus() != VacationStatus.ENDED) {
			sessions.complete(plan.getSessionId(), userId);
			plan.end();
		}
		return view(plan, userId);
	}

	private VacationPlan find(Long id, Long userId) {
		VacationPlan plan = vacations.findById(id).orElseThrow(() -> ApiException.notFound("Vacation"));
		// Throws 404 for anyone outside the household.
		sessions.get(plan.getSessionId(), userId);
		return plan;
	}

	private VacationView view(VacationPlan plan, Long userId) {
		return new VacationView(plan.getId(), plan.getDepartureDate(), plan.getReturnDate(), plan.getStatus(),
				plan.getConfirmedAt(), sessions.get(plan.getSessionId(), userId));
	}

}
