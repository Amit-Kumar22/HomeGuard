package com.homeguard.users;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.homeguard.common.api.ApiResponse;
import com.homeguard.common.web.CurrentUserId;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/users/me")
class UserController {

	record UpdateProfileRequest(@NotBlank @Size(max = 80) String name, @NotNull @ValidTimezone String timezone) {
	}

	private final UserService users;

	UserController(UserService users) {
		this.users = users;
	}

	@GetMapping
	ApiResponse<UserResponse> me(@CurrentUserId Long userId) {
		return ApiResponse.of(users.get(userId));
	}

	@PutMapping
	ApiResponse<UserResponse> update(@CurrentUserId Long userId, @Valid @RequestBody UpdateProfileRequest request) {
		return ApiResponse.of(users.update(userId, request.name().strip(), request.timezone()));
	}

}
