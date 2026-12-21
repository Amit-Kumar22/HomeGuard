package com.homeguard.auth;

import java.time.Instant;

import com.homeguard.users.User;
import com.homeguard.users.UserResponse;

record AuthResponse(UserResponse user, String accessToken, Instant accessTokenExpiresAt, String refreshToken) {

	static AuthResponse of(User user, TokenService.Tokens tokens) {
		return new AuthResponse(UserResponse.from(user), tokens.accessToken(), tokens.accessTokenExpiresAt(),
				tokens.refreshToken());
	}

}
