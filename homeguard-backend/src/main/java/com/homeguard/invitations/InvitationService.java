package com.homeguard.invitations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.common.error.ApiException;
import com.homeguard.common.security.SecretCodes;
import com.homeguard.household.HouseholdAccess;
import com.homeguard.household.HouseholdMember;
import com.homeguard.household.HouseholdResponse;
import com.homeguard.household.HouseholdRole;
import com.homeguard.household.HouseholdService;

@Service
@Transactional
public class InvitationService {

	public record CreatedInvitation(Long id, String code, HouseholdRole role, Instant expiresAt, int maxUses) {
	}

	public record InvitationSummary(Long id, HouseholdRole role, Instant expiresAt, int maxUses, int usedCount) {
	}

	private static final int CODE_LENGTH = 10;

	private final InvitationRepository invitations;

	private final HouseholdService households;

	private final HouseholdAccess access;

	private final Clock clock;

	InvitationService(InvitationRepository invitations, HouseholdService households, HouseholdAccess access,
			Clock clock) {
		this.invitations = invitations;
		this.households = households;
		this.access = access;
		this.clock = clock;
	}

	/** The code is returned once and only its hash is stored. */
	public CreatedInvitation create(Long householdId, HouseholdRole role, Duration validFor, int maxUses,
			Long userId) {
		HouseholdMember inviter = access.requireAdmin(householdId, userId);
		if (role == HouseholdRole.OWNER) {
			throw ApiException.conflict("Invite the person first, then make them an owner");
		}
		if (role == HouseholdRole.ADMIN && inviter.getRole() != HouseholdRole.OWNER) {
			throw ApiException.forbidden("Only an owner can invite an admin");
		}
		String code = SecretCodes.readable(CODE_LENGTH);
		Invitation saved = invitations.save(new Invitation(householdId, SecretCodes.sha256(code), role,
				clock.instant().plus(validFor), maxUses, userId));
		return new CreatedInvitation(saved.getId(), code, role, saved.getExpiresAt(), maxUses);
	}

	@Transactional(readOnly = true)
	public List<InvitationSummary> listUsable(Long householdId, Long userId) {
		access.requireAdmin(householdId, userId);
		Instant now = clock.instant();
		return invitations.findByHouseholdIdOrderByIdDesc(householdId)
			.stream()
			.filter(i -> i.isUsable(now))
			.map(i -> new InvitationSummary(i.getId(), i.getRole(), i.getExpiresAt(), i.getMaxUses(),
					i.getUsedCount()))
			.toList();
	}

	public void revoke(Long householdId, Long invitationId, Long userId) {
		access.requireAdmin(householdId, userId);
		invitations.findByIdAndHouseholdId(invitationId, householdId)
			.orElseThrow(() -> ApiException.notFound("Invitation"))
			.revoke(clock.instant());
	}

	/** Fails before an account is created when the code is wrong. */
	@Transactional
	public void requireUsable(String code) {
		findUsable(code);
	}

	public HouseholdResponse redeem(String code, Long userId) {
		Invitation invitation = findUsable(code);
		HouseholdResponse joined = households.join(invitation.getHouseholdId(), userId, invitation.getRole());
		invitation.use();
		return joined;
	}

	private Invitation findUsable(String code) {
		String normalized = code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
		return invitations.findByCodeHash(SecretCodes.sha256(normalized))
			.filter(i -> i.isUsable(clock.instant()))
			.orElseThrow(() -> ApiException.notFound("A valid invitation for this code"));
	}

}
