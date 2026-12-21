package com.homeguard.users;

public record UserResponse(Long id, String name, String email, String mobile, String timezone) {

	public static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getMobile(), user.getTimezone());
	}

}
