package com.homeguard.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.common.error.ApiException;
import com.homeguard.common.error.ErrorCode;
import com.homeguard.common.security.SecretCodes;
import com.homeguard.users.ContactNormalizer;
import com.homeguard.users.User;
import com.homeguard.users.UserRepository;

@Service
class PasswordResetService {

	record ResetCodeCreated(String email, String code) {
	}

	static final Duration VALID_FOR = Duration.ofMinutes(15);

	private final UserRepository users;

	private final PasswordResetCodeRepository codes;

	private final TokenService tokens;

	private final PasswordEncoder passwords;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	PasswordResetService(UserRepository users, PasswordResetCodeRepository codes, TokenService tokens,
			PasswordEncoder passwords, ApplicationEventPublisher events, Clock clock) {
		this.users = users;
		this.codes = codes;
		this.tokens = tokens;
		this.passwords = passwords;
		this.events = events;
		this.clock = clock;
	}

	/** Says nothing about whether the account exists. */
	@Transactional
	public void request(String email) {
		String code = SecretCodes.digits(6);
		String hash = passwords.encode(code);
		users.findByEmail(ContactNormalizer.email(email)).filter(User::isActive).ifPresent(user -> {
			codes.save(new PasswordResetCode(user.getId(), hash, clock.instant().plus(VALID_FOR)));
			events.publishEvent(new ResetCodeCreated(user.getEmail(), code));
		});
	}

	// A wrong guess must still be counted, so the failure does not roll back.
	@Transactional(noRollbackFor = ApiException.class)
	public void reset(AuthRequests.Reset request) {
		Instant now = clock.instant();
		User user = users.findByEmail(ContactNormalizer.email(request.email())).orElseThrow(this::invalid);
		PasswordResetCode code = codes.findFirstByUserIdOrderByIdDesc(user.getId())
			.filter(c -> c.isUsable(now))
			.orElseThrow(this::invalid);
		code.recordAttempt();
		if (!passwords.matches(request.resetCode(), code.getCodeHash())) {
			throw invalid();
		}
		code.use(now);
		user.changePassword(passwords.encode(request.newPassword()));
		tokens.endAllSessions(user.getId());
	}

	private ApiException invalid() {
		return new ApiException(ErrorCode.VALIDATION_FAILED, "The code is wrong or has expired");
	}

}
