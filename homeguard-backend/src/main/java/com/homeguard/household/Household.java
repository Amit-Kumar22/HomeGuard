package com.homeguard.household;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "households")
public class Household extends BaseEntity {

	private String name;

	@Column(name = "created_by")
	private Long createdBy;

	protected Household() {
	}

	Household(String name, Long createdBy) {
		this.name = name;
		this.createdBy = createdBy;
	}

	public String getName() {
		return name;
	}

}
