package com.homeguard.users;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User extends BaseEntity {

	private String name;

	private String email;

	private String mobile;

	@Column(name = "password_hash")
	private String passwordHash;

	private String timezone;

	private String status = "ACTIVE";

	protected User() {
	}

	public User(String name, String email, String mobile, String passwordHash, String timezone) {
		this.name = name;
		this.email = email;
		this.mobile = mobile;
		this.passwordHash = passwordHash;
		this.timezone = timezone;
	}

	public void updateProfile(String name, String timezone) {
		this.name = name;
		this.timezone = timezone;
	}

	public void changePassword(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public boolean isActive() {
		return "ACTIVE".equals(status);
	}

	public String getName() {
		return name;
	}

	public String getEmail() {
		return email;
	}

	public String getMobile() {
		return mobile;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public String getTimezone() {
		return timezone;
	}

}
