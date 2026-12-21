package com.homeguard.checklist;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.checklist.ChecklistViews.Response;
import com.homeguard.checklist.ChecklistViews.SessionView;
import com.homeguard.common.api.PageResponse;
import com.homeguard.common.error.ApiException;
import com.homeguard.household.HouseholdAccess;
import com.homeguard.users.User;
import com.homeguard.users.UserRepository;

@Service
@Transactional
class ChecklistSessionService {

	private final ChecklistRepository checklists;

	private final ChecklistItemRepository items;

	private final ChecklistSessionRepository sessions;

	private final ChecklistResponseRepository responses;

	private final UserRepository users;

	private final HouseholdAccess access;

	private final Clock clock;

	ChecklistSessionService(ChecklistRepository checklists, ChecklistItemRepository items,
			ChecklistSessionRepository sessions, ChecklistResponseRepository responses, UserRepository users,
			HouseholdAccess access, Clock clock) {
		this.checklists = checklists;
		this.items = items;
		this.sessions = sessions;
		this.responses = responses;
		this.users = users;
		this.access = access;
		this.clock = clock;
	}

	/** Every item starts unchecked. Nothing is ever ticked on someone's behalf. */
	public SessionView start(Long checklistId, Long householdId, Long userId) {
		access.requireMember(householdId, userId);
		checklists.findVisible(checklistId, householdId).orElseThrow(() -> ApiException.notFound("Checklist"));
		List<ChecklistItem> visible = items.findVisible(List.of(checklistId), householdId);
		if (visible.isEmpty()) {
			throw ApiException.conflict("Add an item to this checklist first");
		}
		ChecklistSession session = sessions.save(
				new ChecklistSession(checklistId, householdId, userId, SessionStatus.IN_PROGRESS, clock.instant()));
		responses.saveAll(visible.stream()
			.map(i -> new ChecklistResponse(session.getId(), i.getId(), i.getText()))
			.toList());
		return view(session);
	}

	@Transactional(readOnly = true)
	public SessionView get(Long id, Long userId) {
		return view(sessions.findById(id).filter(s -> visibleTo(s, userId)).orElseThrow(this::notFound));
	}

	@Transactional(readOnly = true)
	public PageResponse<SessionView> history(Long householdId, int page, int size, Long userId) {
		access.requireMember(householdId, userId);
		Page<ChecklistSession> found = sessions.findByHouseholdIdOrderByStartedAtDescIdDesc(householdId,
				PageRequest.of(page, size));
		return new PageResponse<>(views(found.getContent()), page, size, found.getTotalElements(), found.hasNext());
	}

	public SessionView mark(Long responseId, boolean checked, Long userId) {
		Long sessionId = responses.findById(responseId).orElseThrow(this::notFound).getSessionId();
		ChecklistSession session = lockOpen(sessionId, userId);
		ChecklistResponse response = responses.findById(responseId).orElseThrow(this::notFound);
		if (response.isChecked() != checked) {
			response.mark(checked, userId, clock.instant());
		}
		return view(session);
	}

	/** Items may be left unchecked; the summary then shows what was missed. */
	public SessionView complete(Long id, Long userId) {
		ChecklistSession session = sessions.findLocked(id)
			.filter(s -> visibleTo(s, userId))
			.orElseThrow(this::notFound);
		if (session.getStatus() == SessionStatus.IN_PROGRESS) {
			session.complete(clock.instant());
		}
		return view(session);
	}

	private ChecklistSession lockOpen(Long id, Long userId) {
		ChecklistSession session = sessions.findLocked(id)
			.filter(s -> visibleTo(s, userId))
			.orElseThrow(this::notFound);
		if (session.getStatus() != SessionStatus.IN_PROGRESS) {
			throw ApiException.conflict("This checklist is already finished");
		}
		return session;
	}

	private boolean visibleTo(ChecklistSession session, Long userId) {
		return access.isMember(session.getHouseholdId(), userId);
	}

	private SessionView view(ChecklistSession session) {
		return views(List.of(session)).getFirst();
	}

	private List<SessionView> views(List<ChecklistSession> found) {
		Map<Long, List<ChecklistResponse>> bySession = responses
			.findBySessionIdInOrderById(found.stream().map(ChecklistSession::getId).toList())
			.stream()
			.collect(Collectors.groupingBy(ChecklistResponse::getSessionId));
		Map<Long, Checklist> lists = checklists
			.findAllById(found.stream().map(ChecklistSession::getChecklistId).collect(Collectors.toSet()))
			.stream()
			.collect(Collectors.toMap(Checklist::getId, c -> c));
		Map<Long, String> names = users
			.findAllById(Stream
				.concat(found.stream().map(ChecklistSession::getStartedBy),
						bySession.values().stream().flatMap(List::stream).map(ChecklistResponse::getCheckedBy))
				.filter(Objects::nonNull)
				.collect(Collectors.toSet()))
			.stream()
			.collect(Collectors.toMap(User::getId, User::getName));
		return found.stream().map(s -> {
			Checklist list = lists.get(s.getChecklistId());
			List<ChecklistResponse> answers = bySession.getOrDefault(s.getId(), List.of());
			long done = answers.stream().filter(ChecklistResponse::isChecked).count();
			return new SessionView(s.getId(), s.getChecklistId(), list.getType(), list.getTitle(), s.getStatus(),
					names.get(s.getStartedBy()), s.getStartedAt(), s.getCompletedAt(),
					answers.isEmpty() ? 0 : (int) (done * 100 / answers.size()),
					answers.stream()
						.map(r -> new Response(r.getId(), r.getItemText(), r.isChecked(),
								r.getCheckedBy() == null ? null : names.get(r.getCheckedBy()), r.getCheckedAt()))
						.toList());
		}).toList();
	}

	private ApiException notFound() {
		return ApiException.notFound("Checklist session");
	}

}
