package com.homeguard.checklist;

import java.time.Instant;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "checklist_responses")
class ChecklistResponse extends BaseEntity {

	@Column(name = "session_id")
	private Long sessionId;

	@Column(name = "item_id")
	private Long itemId;

	@Column(name = "item_text")
	private String itemText;

	private boolean checked;

	@Column(name = "checked_by")
	private Long checkedBy;

	@Column(name = "checked_at")
	private Instant checkedAt;

	protected ChecklistResponse() {
	}

	ChecklistResponse(Long sessionId, Long itemId, String itemText) {
		this.sessionId = sessionId;
		this.itemId = itemId;
		this.itemText = itemText;
	}

	void mark(boolean checked, Long userId, Instant now) {
		this.checked = checked;
		checkedBy = checked ? userId : null;
		checkedAt = checked ? now : null;
	}

	Long getSessionId() {
		return sessionId;
	}

	Long getItemId() {
		return itemId;
	}

	String getItemText() {
		return itemText;
	}

	boolean isChecked() {
		return checked;
	}

	Long getCheckedBy() {
		return checkedBy;
	}

	Instant getCheckedAt() {
		return checkedAt;
	}

}
