package com.homeguard.activities;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "activity_templates")
class ActivityTemplate extends BaseEntity {

	/** Null for the built-in templates every household sees. */
	@Column(name = "household_id")
	private Long householdId;

	private String code;

	private String title;

	@Column(name = "default_interval_min")
	private int defaultIntervalMin;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private ActivityPriority priority;

	private boolean active;

	protected ActivityTemplate() {
	}

	String getCode() {
		return code;
	}

	String getTitle() {
		return title;
	}

	int getDefaultIntervalMin() {
		return defaultIntervalMin;
	}

	ActivityPriority getPriority() {
		return priority;
	}

}
