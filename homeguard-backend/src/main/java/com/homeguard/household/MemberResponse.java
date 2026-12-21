package com.homeguard.household;

import java.time.Instant;

public record MemberResponse(Long userId, String name, HouseholdRole role, Instant joinedAt) {

	static MemberResponse from(HouseholdMember member) {
		return new MemberResponse(member.getUser().getId(), member.getUser().getName(), member.getRole(),
				member.getJoinedAt());
	}

}
