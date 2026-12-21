package com.homeguard.invitations;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.homeguard.common.persistence.BaseEntity;
import com.homeguard.household.HouseholdRole;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "invitations")
class Invitation extends BaseEntity {

	@Column(name = "household_id")
	private Long householdId;

	@Column(name = "code_hash")
	private String codeHash;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private HouseholdRole role;

	@Column(name = "expires_at")
	private Instant expiresAt;

	@Column(name = "max_uses")
	private int maxUses;

	@Column(name = "used_count")
	private int usedCount;

	@Column(name = "revoked_at")
	private Instant revokedAt;

	@Column(name = "created_by")
	private Long createdBy;

	protected Invitation() {
	}

	Invitation(Long householdId, String codeHash, HouseholdRole role, Instant expiresAt, int maxUses, Long createdBy) {
		this.householdId = householdId;
		this.codeHash = codeHash;
		this.role = role;
		this.expiresAt = expiresAt;
		this.maxUses = maxUses;
		this.createdBy = createdBy;
	}

	boolean isUsable(Instant now) {
		return revokedAt == null && usedCount < maxUses && now.isBefore(expiresAt);
	}

	void use() {
		usedCount++;
	}

	void revoke(Instant now) {
		if (revokedAt == null) {
			revokedAt = now;
		}
	}

	Long getHouseholdId() {
		return householdId;
	}

	HouseholdRole getRole() {
		return role;
	}

	Instant getExpiresAt() {
		return expiresAt;
	}

	int getMaxUses() {
		return maxUses;
	}

	int getUsedCount() {
		return usedCount;
	}

}
