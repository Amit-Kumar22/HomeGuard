package com.homeguard.checklist;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.checklist.ChecklistViews.ChecklistView;
import com.homeguard.checklist.ChecklistViews.Item;
import com.homeguard.common.error.ApiException;
import com.homeguard.household.HouseholdAccess;

/** Checklists and their items. Built-in ones are shared; households only add to them. */
@Service
@Transactional
class ChecklistService {

	private static final int MAX_ITEMS = 60;

	private final ChecklistRepository checklists;

	private final ChecklistItemRepository items;

	private final ChecklistSessionRepository sessions;

	private final HouseholdAccess access;

	ChecklistService(ChecklistRepository checklists, ChecklistItemRepository items,
			ChecklistSessionRepository sessions, HouseholdAccess access) {
		this.checklists = checklists;
		this.items = items;
		this.sessions = sessions;
		this.access = access;
	}

	@Transactional(readOnly = true)
	public List<ChecklistView> list(Long householdId, Long userId) {
		access.requireMember(householdId, userId);
		List<Checklist> visible = checklists.findVisible(householdId);
		Map<Long, List<ChecklistItem>> byChecklist = items
			.findVisible(visible.stream().map(Checklist::getId).toList(), householdId)
			.stream()
			.collect(Collectors.groupingBy(ChecklistItem::getChecklistId));
		return visible.stream()
			.map(c -> view(c, byChecklist.getOrDefault(c.getId(), List.of()), householdId))
			.toList();
	}

	public ChecklistView create(Long householdId, String title, List<String> texts, Long userId) {
		access.requireMember(householdId, userId);
		Checklist checklist = checklists.save(new Checklist(householdId, ChecklistType.CUSTOM, title));
		for (int i = 0; i < texts.size(); i++) {
			items.save(new ChecklistItem(checklist.getId(), householdId, texts.get(i).strip(), i + 1));
		}
		return view(checklist, items.findVisible(List.of(checklist.getId()), householdId), householdId);
	}

	public Item addItem(Long checklistId, Long householdId, String text, Long userId) {
		access.requireMember(householdId, userId);
		checklists.findVisible(checklistId, householdId).orElseThrow(() -> ApiException.notFound("Checklist"));
		List<ChecklistItem> existing = items.findVisible(List.of(checklistId), householdId);
		if (existing.size() >= MAX_ITEMS) {
			throw ApiException.conflict("This checklist is full");
		}
		int position = existing.isEmpty() ? 1 : existing.getLast().getPosition() + 1;
		return item(items.save(new ChecklistItem(checklistId, householdId, text, position)));
	}

	public void removeItem(Long itemId, Long userId) {
		ChecklistItem item = items.findById(itemId)
			.filter(ChecklistItem::isActive)
			// Built-in items have no household, so nobody can remove them.
			.filter(i -> i.getHouseholdId() != null && access.isMember(i.getHouseholdId(), userId))
			.orElseThrow(() -> ApiException.notFound("Checklist item"));
		item.deactivate();
	}

	private ChecklistView view(Checklist checklist, List<ChecklistItem> visible, Long householdId) {
		Long open = sessions
			.findFirstByHouseholdIdAndChecklistIdAndStatusOrderByIdDesc(householdId, checklist.getId(),
					SessionStatus.IN_PROGRESS)
			.map(ChecklistSession::getId)
			.orElse(null);
		return new ChecklistView(checklist.getId(), checklist.getType(), checklist.getTitle(),
				checklist.getHouseholdId() != null, visible.stream().map(ChecklistService::item).toList(), open);
	}

	private static Item item(ChecklistItem item) {
		return new Item(item.getId(), item.getText(), item.getHouseholdId() != null);
	}

}
