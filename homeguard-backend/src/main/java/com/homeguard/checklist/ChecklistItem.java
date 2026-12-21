package com.homeguard.checklist;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "checklist_items")
class ChecklistItem extends BaseEntity {

	@Column(name = "checklist_id")
	private Long checklistId;

	@Column(name = "household_id")
	private Long householdId;

	private String text;

	private int position;

	private boolean active = true;

	protected ChecklistItem() {
	}

	ChecklistItem(Long checklistId, Long householdId, String text, int position) {
		this.checklistId = checklistId;
		this.householdId = householdId;
		this.text = text;
		this.position = position;
	}

	void deactivate() {
		active = false;
	}

	Long getChecklistId() {
		return checklistId;
	}

	Long getHouseholdId() {
		return householdId;
	}

	String getText() {
		return text;
	}

	int getPosition() {
		return position;
	}

	boolean isActive() {
		return active;
	}

}
