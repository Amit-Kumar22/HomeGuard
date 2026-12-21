package com.homeguard.household;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.homeguard.common.persistence.BaseEntity;
import com.homeguard.users.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "household_members")
public class HouseholdMember extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "household_id")
	private Household household;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id")
	private User user;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private HouseholdRole role;

	@Column(name = "joined_at")
	private Instant joinedAt;

	protected HouseholdMember() {
	}

	HouseholdMember(Household household, User user, HouseholdRole role, Instant joinedAt) {
		this.household = household;
		this.user = user;
		this.role = role;
		this.joinedAt = joinedAt;
	}

	void changeRole(HouseholdRole role) {
		this.role = role;
	}

	public Household getHousehold() {
		return household;
	}

	public User getUser() {
		return user;
	}

	public HouseholdRole getRole() {
		return role;
	}

	public Instant getJoinedAt() {
		return joinedAt;
	}

}
