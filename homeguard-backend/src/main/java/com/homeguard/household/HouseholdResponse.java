package com.homeguard.household;

public record HouseholdResponse(Long id, String name, HouseholdRole myRole) {

	public static HouseholdResponse from(HouseholdMember member) {
		return new HouseholdResponse(member.getHousehold().getId(), member.getHousehold().getName(), member.getRole());
	}

}
