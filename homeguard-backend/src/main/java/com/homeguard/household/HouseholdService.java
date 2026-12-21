package com.homeguard.household;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.common.error.ApiException;
import com.homeguard.users.UserRepository;

@Service
@Transactional
public class HouseholdService {

	private final HouseholdRepository households;

	private final HouseholdMemberRepository members;

	private final HouseholdAccess access;

	private final UserRepository users;

	private final Clock clock;

	HouseholdService(HouseholdRepository households, HouseholdMemberRepository members, HouseholdAccess access,
			UserRepository users, Clock clock) {
		this.households = households;
		this.members = members;
		this.access = access;
		this.users = users;
		this.clock = clock;
	}

	public HouseholdResponse create(String name, Long userId) {
		Household household = households.save(new Household(name, userId));
		return HouseholdResponse.from(addMember(household, userId, HouseholdRole.OWNER));
	}

	@Transactional(readOnly = true)
	public List<HouseholdResponse> list(Long userId) {
		return members.findByUserIdOrderByJoinedAt(userId).stream().map(HouseholdResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public HouseholdResponse get(Long householdId, Long userId) {
		return HouseholdResponse.from(access.requireMember(householdId, userId));
	}

	@Transactional(readOnly = true)
	public List<MemberResponse> members(Long householdId, Long userId) {
		access.requireMember(householdId, userId);
		return members.findByHouseholdIdOrderByJoinedAt(householdId).stream().map(MemberResponse::from).toList();
	}

	/** Called after an invitation has been verified. */
	public HouseholdResponse join(Long householdId, Long userId, HouseholdRole role) {
		Household household = lock(householdId);
		if (members.existsByHouseholdIdAndUserId(householdId, userId)) {
			throw ApiException.conflict("You are already a member of this household");
		}
		return HouseholdResponse.from(addMember(household, userId, role));
	}

	public void removeMember(Long householdId, Long targetId, Long actorId) {
		lock(householdId);
		HouseholdMember actor = access.requireAdmin(householdId, actorId);
		if (targetId.equals(actorId)) {
			throw ApiException.conflict("Use leave household to remove yourself");
		}
		HouseholdMember target = findTarget(householdId, targetId);
		if (actor.getRole() != HouseholdRole.OWNER && target.getRole() != HouseholdRole.MEMBER) {
			throw ApiException.forbidden("Admins can remove members only");
		}
		members.delete(target);
	}

	public MemberResponse changeRole(Long householdId, Long targetId, HouseholdRole role, Long actorId) {
		lock(householdId);
		access.requireOwner(householdId, actorId);
		HouseholdMember target = findTarget(householdId, targetId);
		if (role != HouseholdRole.OWNER) {
			requireAnotherOwner(householdId, target);
		}
		target.changeRole(role);
		return MemberResponse.from(target);
	}

	public void leave(Long householdId, Long userId) {
		lock(householdId);
		HouseholdMember member = access.requireMember(householdId, userId);
		requireAnotherOwner(householdId, member);
		members.delete(member);
	}

	private void requireAnotherOwner(Long householdId, HouseholdMember leaving) {
		if (leaving.getRole() == HouseholdRole.OWNER
				&& members.countByHouseholdIdAndRole(householdId, HouseholdRole.OWNER) < 2) {
			throw ApiException.conflict("Make another member an owner first");
		}
	}

	private Household lock(Long householdId) {
		return households.findLocked(householdId).orElseThrow(() -> ApiException.notFound("Household"));
	}

	private HouseholdMember findTarget(Long householdId, Long userId) {
		return members.findByHouseholdIdAndUserId(householdId, userId)
			.orElseThrow(() -> ApiException.notFound("Member"));
	}

	private HouseholdMember addMember(Household household, Long userId, HouseholdRole role) {
		return members
			.save(new HouseholdMember(household, users.getReferenceById(userId), role, clock.instant()));
	}

}
