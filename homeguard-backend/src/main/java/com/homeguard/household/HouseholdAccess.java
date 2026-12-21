package com.homeguard.household;

import org.springframework.stereotype.Component;

import com.homeguard.common.error.ApiException;

/**
 * The single place that decides whether a user may touch a household's data. Outsiders get 404, so
 * they cannot learn which household ids exist.
 */
@Component
public class HouseholdAccess {

	private final HouseholdMemberRepository members;

	private final HouseholdRepository households;

	HouseholdAccess(HouseholdMemberRepository members, HouseholdRepository households) {
		this.members = members;
		this.households = households;
	}

	/** For operations that must not run twice at once in the same household. */
	public void lockHousehold(Long householdId, Long userId) {
		requireMember(householdId, userId);
		households.findLocked(householdId);
	}

	public boolean isMember(Long householdId, Long userId) {
		return members.existsByHouseholdIdAndUserId(householdId, userId);
	}

	public HouseholdMember requireMember(Long householdId, Long userId) {
		return members.findByHouseholdIdAndUserId(householdId, userId)
			.orElseThrow(() -> ApiException.notFound("Household"));
	}

	public HouseholdMember requireAdmin(Long householdId, Long userId) {
		HouseholdMember member = requireMember(householdId, userId);
		if (!member.getRole().canAdminister()) {
			throw ApiException.forbidden("Only an owner or admin can do this");
		}
		return member;
	}

	public HouseholdMember requireOwner(Long householdId, Long userId) {
		HouseholdMember member = requireMember(householdId, userId);
		if (member.getRole() != HouseholdRole.OWNER) {
			throw ApiException.forbidden("Only an owner can do this");
		}
		return member;
	}

}
