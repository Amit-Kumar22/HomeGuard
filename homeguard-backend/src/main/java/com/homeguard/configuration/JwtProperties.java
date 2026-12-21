package com.homeguard.configuration;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("homeguard.jwt")
public record JwtProperties(String secret, String issuer, Duration accessTokenTtl, Duration refreshTokenTtl) {

	public JwtProperties {
		if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
			throw new IllegalArgumentException("JWT_SECRET must be set and at least 32 bytes long");
		}
	}

	@Override
	public String toString() {
		return "JwtProperties[secret=***, issuer=" + issuer + "]";
	}

}
