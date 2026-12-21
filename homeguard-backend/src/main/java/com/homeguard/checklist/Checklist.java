package com.homeguard.checklist;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "checklists")
class Checklist extends BaseEntity {

	@Column(name = "household_id")
	private Long householdId;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private ChecklistType type;

	private String title;

	private boolean active = true;

	protected Checklist() {
	}

	Checklist(Long householdId, ChecklistType type, String title) {
		this.householdId = householdId;
		this.type = type;
		this.title = title;
	}

	Long getHouseholdId() {
		return householdId;
	}

	ChecklistType getType() {
		return type;
	}

	String getTitle() {
		return title;
	}

	boolean isActive() {
		return active;
	}

}
