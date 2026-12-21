package com.homeguard.household;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.homeguard.common.api.ApiResponse;
import com.homeguard.common.web.CurrentUserId;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/households")
class HouseholdController {

	record CreateHouseholdRequest(@NotBlank @Size(max = 80) String name) {
	}

	record ChangeRoleRequest(@NotNull HouseholdRole role) {
	}

	private final HouseholdService households;

	HouseholdController(HouseholdService households) {
		this.households = households;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	ApiResponse<HouseholdResponse> create(@CurrentUserId Long userId,
			@Valid @RequestBody CreateHouseholdRequest request) {
		return ApiResponse.of(households.create(request.name().strip(), userId));
	}

	@GetMapping
	ApiResponse<List<HouseholdResponse>> list(@CurrentUserId Long userId) {
		return ApiResponse.of(households.list(userId));
	}

	@GetMapping("/{id}")
	ApiResponse<HouseholdResponse> get(@CurrentUserId Long userId, @PathVariable Long id) {
		return ApiResponse.of(households.get(id, userId));
	}

	@GetMapping("/{id}/members")
	ApiResponse<List<MemberResponse>> members(@CurrentUserId Long userId, @PathVariable Long id) {
		return ApiResponse.of(households.members(id, userId));
	}

	@DeleteMapping("/{id}/members/{memberId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void remove(@CurrentUserId Long userId, @PathVariable Long id, @PathVariable Long memberId) {
		households.removeMember(id, memberId, userId);
	}

	@PutMapping("/{id}/members/{memberId}/role")
	ApiResponse<MemberResponse> changeRole(@CurrentUserId Long userId, @PathVariable Long id,
			@PathVariable Long memberId, @Valid @RequestBody ChangeRoleRequest request) {
		return ApiResponse.of(households.changeRole(id, memberId, request.role(), userId));
	}

	@PostMapping("/{id}/leave")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void leave(@CurrentUserId Long userId, @PathVariable Long id) {
		households.leave(id, userId);
	}

}
