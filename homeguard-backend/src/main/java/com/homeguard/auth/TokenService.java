package com.homeguard.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.common.error.ApiException;
import com.homeguard.common.error.ErrorCode;
import com.homeguard.common.security.SecretCodes;
import com.homeguard.configuration.JwtProperties;
import com.homeguard.users.User;
import com.homeguard.users.UserRepository;

@Service
@Transactional
class TokenService {

	record Tokens(String accessToken, Instant accessTokenExpiresAt, String refreshToken) {
	}

	/** A phone that lost the reply to a refresh may retry with the old token for this long. */
	static final Duration RETRY_GRACE = Duration.ofSeconds(60);

	private static final Logger log = LoggerFactory.getLogger(TokenService.class);

	private final RefreshTokenRepository refreshTokens;

	private final UserRepository users;

	private final JwtEncoder encoder;

	private final JwtProperties properties;

	private final Clock clock;

	TokenService(RefreshTokenRepository refreshTokens, UserRepository users, JwtEncoder encoder,
			JwtProperties properties, Clock clock) {
		this.refreshTokens = refreshTokens;
		this.users = users;
		this.encoder = encoder;
		this.properties = properties;
		this.clock = clock;
	}

	Tokens startSession(Long userId) {
		String raw = SecretCodes.token();
		save(userId, raw, UUID.randomUUID().toString());
		return tokens(userId, raw);
	}

	// The family revocation below must be kept even though the request fails.
	@Transactional(noRollbackFor = ApiException.class)
	Tokens refresh(String rawToken) {
		Instant now = clock.instant();
		RefreshToken current = refreshTokens.findByTokenHash(SecretCodes.sha256(rawToken))
			.orElseThrow(TokenService::invalid);
		if (!now.isBefore(current.getExpiresAt())
				|| !users.findById(current.getUserId()).filter(User::isActive).isPresent()) {
			throw invalid();
		}
		if (current.getRevokedAt() != null && !isHonestRetry(current, now)) {
			if (current.getReplacedById() != null) {
				log.warn("Refresh token reuse for user {}; ending that session", current.getUserId());
				refreshTokens.revokeFamily(current.getFamilyId(), now);
			}
			throw invalid();
		}
		String raw = SecretCodes.token();
		RefreshToken next = save(current.getUserId(), raw, current.getFamilyId());
		if (current.getRevokedAt() == null) {
			current.replaceWith(next, now);
		}
		return tokens(current.getUserId(), raw);
	}

	void endSession(String rawToken, Long userId) {
		refreshTokens.findByTokenHash(SecretCodes.sha256(rawToken))
			.filter(t -> t.getUserId().equals(userId))
			.ifPresent(t -> refreshTokens.revokeFamily(t.getFamilyId(), clock.instant()));
	}

	void endAllSessions(Long userId) {
		refreshTokens.revokeAllForUser(userId, clock.instant());
	}

	private boolean isHonestRetry(RefreshToken token, Instant now) {
		return token.getReplacedById() != null && now.isBefore(token.getRevokedAt().plus(RETRY_GRACE))
				&& refreshTokens.existsByFamilyIdAndRevokedAtIsNull(token.getFamilyId());
	}

	private RefreshToken save(Long userId, String raw, String familyId) {
		return refreshTokens.save(new RefreshToken(userId, SecretCodes.sha256(raw), familyId,
				clock.instant().plus(properties.refreshTokenTtl())));
	}

	private Tokens tokens(Long userId, String refreshToken) {
		Instant now = clock.instant();
		Instant expiresAt = now.plus(properties.accessTokenTtl());
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(properties.issuer())
			.subject(userId.toString())
			.issuedAt(now)
			.expiresAt(expiresAt)
			.build();
		String access = encoder
			.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
			.getTokenValue();
		return new Tokens(access, expiresAt, refreshToken);
	}

	private static ApiException invalid() {
		return new ApiException(ErrorCode.UNAUTHENTICATED, "Please sign in again");
	}

}
