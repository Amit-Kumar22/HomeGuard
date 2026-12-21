package com.homeguard.auth;

import java.time.Instant;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "password_reset_codes")
class PasswordResetCode extends BaseEntity {

	private static final int MAX_ATTEMPTS = 5;

	@Column(name = "user_id")
	private Long userId;

	@Column(name = "code_hash")
	private String codeHash;

	@Column(name = "expires_at")
	private Instant expiresAt;

	private int attempts;

	@Column(name = "used_at")
	private Instant usedAt;

	protected PasswordResetCode() {
	}

	PasswordResetCode(Long userId, String codeHash, Instant expiresAt) {
		this.userId = userId;
		this.codeHash = codeHash;
		this.expiresAt = expiresAt;
	}

	boolean isUsable(Instant now) {
		return usedAt == null && attempts < MAX_ATTEMPTS && now.isBefore(expiresAt);
	}

	void recordAttempt() {
		attempts++;
	}

	void use(Instant now) {
		usedAt = now;
	}

	String getCodeHash() {
		return codeHash;
	}

}
