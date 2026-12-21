package com.homeguard.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.common.error.ApiException;
import com.homeguard.common.error.ErrorCode;
import com.homeguard.invitations.InvitationService;
import com.homeguard.users.ContactNormalizer;
import com.homeguard.users.User;
import com.homeguard.users.UserRepository;

@Service
class AuthService {

	private final UserRepository users;

	private final InvitationService invitations;

	private final TokenService tokens;

	private final PasswordEncoder passwords;

	private final String setupCode;

	/** Checked when the account does not exist, so response time does not reveal that. */
	private final String unknownUserHash;

	AuthService(UserRepository users, InvitationService invitations, TokenService tokens, PasswordEncoder passwords,
			@Value("${homeguard.registration.setup-code}") String setupCode) {
		this.users = users;
		this.invitations = invitations;
		this.tokens = tokens;
		this.passwords = passwords;
		this.setupCode = setupCode;
		this.unknownUserHash = passwords.encode("no-such-user");
	}

	@Transactional
	public AuthResponse register(AuthRequests.Register request) {
		boolean firstAccount = isSetupCode(request.accessCode()) && users.count() == 0;
		if (!firstAccount) {
			// Checked first, so strangers cannot probe which contacts are registered.
			invitations.requireUsable(request.accessCode());
		}
		String email = ContactNormalizer.email(request.email());
		String mobile = ContactNormalizer.mobile(request.mobile());
		if ((email != null && users.existsByEmail(email)) || (mobile != null && users.existsByMobile(mobile))) {
			throw ApiException.conflict("An account with this email or mobile number already exists");
		}
		User user = users.saveAndFlush(new User(request.name().strip(), email, mobile,
				passwords.encode(request.password()), request.timezone()));
		if (!firstAccount) {
			invitations.redeem(request.accessCode(), user.getId());
		}
		return AuthResponse.of(user, tokens.startSession(user.getId()));
	}

	@Transactional
	public AuthResponse login(AuthRequests.Login request) {
		Optional<User> user = find(request.identifier());
		boolean matches = passwords.matches(request.password(), user.map(User::getPasswordHash).orElse(unknownUserHash));
		if (!matches || user.isEmpty() || !user.get().isActive()) {
			throw new ApiException(ErrorCode.UNAUTHENTICATED, "The login details are not correct");
		}
		return AuthResponse.of(user.get(), tokens.startSession(user.get().getId()));
	}

	private Optional<User> find(String identifier) {
		String mobile = ContactNormalizer.mobile(identifier);
		return mobile != null ? users.findByMobile(mobile) : users.findByEmail(ContactNormalizer.email(identifier));
	}

	private boolean isSetupCode(String code) {
		return !setupCode.isBlank() && MessageDigest.isEqual(setupCode.getBytes(StandardCharsets.UTF_8),
				code.strip().getBytes(StandardCharsets.UTF_8));
	}

}
