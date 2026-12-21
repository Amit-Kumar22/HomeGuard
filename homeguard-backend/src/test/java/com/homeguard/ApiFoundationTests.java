package com.homeguard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class ApiFoundationTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	JwtEncoder encoder;

	@Test
	void healthIsPublicAndHidesDetails() throws Exception {
		mvc.perform(get("/actuator/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"))
			.andExpect(jsonPath("$.components").doesNotExist());
	}

	@Test
	void missingTokenReturnsStandardError() throws Exception {
		mvc.perform(get("/api/v1/households"))
			.andExpect(status().isUnauthorized())
			.andExpect(header().exists("X-Trace-Id"))
			.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
			.andExpect(jsonPath("$.traceId").isNotEmpty())
			.andExpect(jsonPath("$.timestamp").isString());
	}

	@Test
	void validTokenPassesSecurityAndUnknownRouteIs404() throws Exception {
		mvc.perform(get("/api/v1/nope").header("Authorization", "Bearer " + token("homeguard", 60)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void expiredTokenIsRejected() throws Exception {
		mvc.perform(get("/api/v1/nope").header("Authorization", "Bearer " + token("homeguard", -120)))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void tokenFromAnotherIssuerIsRejected() throws Exception {
		mvc.perform(get("/api/v1/nope").header("Authorization", "Bearer " + token("someone-else", 60)))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void apiDocsAreOffByDefault() throws Exception {
		mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
	}

	private String token(String issuer, long expiresInSeconds) {
		Instant expiry = Instant.now().plusSeconds(expiresInSeconds);
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(issuer)
			.subject("1")
			.issuedAt(expiry.minusSeconds(900))
			.expiresAt(expiry)
			.build();
		return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
			.getTokenValue();
	}

}
