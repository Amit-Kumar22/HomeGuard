package com.homeguard.invitations;

import java.time.Duration;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.homeguard.common.api.ApiResponse;
import com.homeguard.common.web.CurrentUserId;
import com.homeguard.common.web.RateLimiter;
import com.homeguard.household.HouseholdResponse;
import com.homeguard.household.HouseholdRole;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/households")
class InvitationController {

	/** Hours default to 48 and uses to 1. */
	record InviteRequest(@NotNull HouseholdRole role, @Min(1) @Max(168) Integer expiresInHours,
			@Min(1) @Max(20) Integer maxUses) {
	}

	record JoinRequest(@NotBlank @Size(max = 32) String code) {
	}

	private final InvitationService invitations;

	private final RateLimiter limiter;

	InvitationController(InvitationService invitations, RateLimiter limiter) {
		this.invitations = invitations;
		this.limiter = limiter;
	}

	@PostMapping("/{id}/invite")
	@ResponseStatus(HttpStatus.CREATED)
	ApiResponse<InvitationService.CreatedInvitation> invite(@CurrentUserId Long userId, @PathVariable Long id,
			@Valid @RequestBody InviteRequest request) {
		limiter.check("invite:" + userId, 20, Duration.ofHours(1));
		int hours = request.expiresInHours() == null ? 48 : request.expiresInHours();
		int uses = request.maxUses() == null ? 1 : request.maxUses();
		return ApiResponse.of(invitations.create(id, request.role(), Duration.ofHours(hours), uses, userId));
	}

	@GetMapping("/{id}/invitations")
	ApiResponse<List<InvitationService.InvitationSummary>> list(@CurrentUserId Long userId, @PathVariable Long id) {
		return ApiResponse.of(invitations.listUsable(id, userId));
	}

	@DeleteMapping("/{id}/invitations/{invitationId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void revoke(@CurrentUserId Long userId, @PathVariable Long id, @PathVariable Long invitationId) {
		invitations.revoke(id, invitationId, userId);
	}

	@PostMapping("/join")
	ApiResponse<HouseholdResponse> join(@CurrentUserId Long userId, @Valid @RequestBody JoinRequest request) {
		limiter.check("join:" + userId, 10, Duration.ofMinutes(15));
		return ApiResponse.of(invitations.redeem(request.code(), userId));
	}

}
