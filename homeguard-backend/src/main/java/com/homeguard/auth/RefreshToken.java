package com.homeguard.auth;

import java.time.Instant;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "refresh_tokens")
class RefreshToken extends BaseEntity {

	@Column(name = "user_id")
	private Long userId;

	@Column(name = "token_hash")
	private String tokenHash;

	/** Shared by every token descended from one login. */
	@Column(name = "family_id")
	private String familyId;

	@Column(name = "expires_at")
	private Instant expiresAt;

	@Column(name = "revoked_at")
	private Instant revokedAt;

	@Column(name = "replaced_by_id")
	private Long replacedById;

	protected RefreshToken() {
	}

	RefreshToken(Long userId, String tokenHash, String familyId, Instant expiresAt) {
		this.userId = userId;
		this.tokenHash = tokenHash;
		this.familyId = familyId;
		this.expiresAt = expiresAt;
	}

	void replaceWith(RefreshToken next, Instant now) {
		revokedAt = now;
		replacedById = next.getId();
	}

	Long getUserId() {
		return userId;
	}

	String getFamilyId() {
		return familyId;
	}

	Instant getExpiresAt() {
		return expiresAt;
	}

	Instant getRevokedAt() {
		return revokedAt;
	}

	Long getReplacedById() {
		return replacedById;
	}

}
