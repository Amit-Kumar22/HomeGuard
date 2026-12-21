package com.homeguard.household;

public enum HouseholdRole {

	OWNER, ADMIN, MEMBER;

	public boolean canAdminister() {
		return this != MEMBER;
	}

}
