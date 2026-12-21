package com.homeguard.auth;

import java.time.Duration;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.homeguard.common.api.ApiResponse;
import com.homeguard.common.web.CurrentUserId;
import com.homeguard.common.web.RateLimiter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

	private static final Duration WINDOW = Duration.ofMinutes(15);

	private final AuthService auth;

	private final TokenService tokens;

	private final PasswordResetService resets;

	private final RateLimiter limiter;

	AuthController(AuthService auth, TokenService tokens, PasswordResetService resets, RateLimiter limiter) {
		this.auth = auth;
		this.tokens = tokens;
		this.resets = resets;
		this.limiter = limiter;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	ApiResponse<AuthResponse> register(@Valid @RequestBody AuthRequests.Register request, HttpServletRequest http) {
		limiter.check("register:" + http.getRemoteAddr(), 10, WINDOW);
		return ApiResponse.of(auth.register(request));
	}

	@PostMapping("/login")
	ApiResponse<AuthResponse> login(@Valid @RequestBody AuthRequests.Login request, HttpServletRequest http) {
		limiter.check("login-ip:" + http.getRemoteAddr(), 50, WINDOW);
		limiter.check("login:" + http.getRemoteAddr() + ":" + key(request.identifier()), 10, WINDOW);
		return ApiResponse.of(auth.login(request));
	}

	@PostMapping("/refresh")
	ApiResponse<TokenService.Tokens> refresh(@Valid @RequestBody AuthRequests.Refresh request,
			HttpServletRequest http) {
		limiter.check("refresh:" + http.getRemoteAddr(), 120, WINDOW);
		return ApiResponse.of(tokens.refresh(request.refreshToken()));
	}

	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logout(@CurrentUserId Long userId, @Valid @RequestBody AuthRequests.Refresh request) {
		tokens.endSession(request.refreshToken(), userId);
	}

	@PostMapping("/password-reset/request")
	@ResponseStatus(HttpStatus.ACCEPTED)
	void requestReset(@Valid @RequestBody AuthRequests.ResetRequest request, HttpServletRequest http) {
		limiter.check("reset-request-ip:" + http.getRemoteAddr(), 10, WINDOW);
		limiter.check("reset-request:" + key(request.email()), 3, Duration.ofHours(1));
		resets.request(request.email());
	}

	@PostMapping("/password-reset")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void reset(@Valid @RequestBody AuthRequests.Reset request, HttpServletRequest http) {
		limiter.check("reset:" + http.getRemoteAddr(), 20, WINDOW);
		resets.reset(request);
	}

	private static String key(String identifier) {
		return identifier.strip().toLowerCase(Locale.ROOT);
	}

}
