package com.homeguard.configuration;

import java.io.IOException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

import com.homeguard.common.error.ApiError;
import com.homeguard.common.error.ErrorCode;

import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

@Configuration
class SecurityConfig {

	private static final String[] PUBLIC_POSTS = { "/api/v1/auth/register", "/api/v1/auth/login",
			"/api/v1/auth/refresh", "/api/v1/auth/password-reset", "/api/v1/auth/password-reset/request" };

	/** springdoc serves these only when API_DOCS_ENABLED is true. */
	private static final String[] API_DOCS = { "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html" };

	@Bean
	SecurityFilterChain api(HttpSecurity http, JsonMapper json) throws Exception {
		AuthenticationEntryPoint unauthenticated = (request, response, ex) -> write(json, response,
				ErrorCode.UNAUTHENTICATED, "Authentication is required");
		AccessDeniedHandler forbidden = (request, response, ex) -> write(json, response, ErrorCode.FORBIDDEN,
				"You are not allowed to do this");
		return http
			// Bearer tokens only: no cookies or sessions, so there is nothing for CSRF to abuse.
			.csrf(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.logout(AbstractHttpConfigurer::disable)
			.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(a -> a.requestMatchers(HttpMethod.POST, PUBLIC_POSTS)
				.permitAll()
				.requestMatchers(HttpMethod.GET, "/actuator/health")
				.permitAll()
				.requestMatchers(HttpMethod.GET, API_DOCS)
				.permitAll()
				.anyRequest()
				.authenticated())
			.oauth2ResourceServer(o -> o.jwt(jwt -> {
			}).authenticationEntryPoint(unauthenticated).accessDeniedHandler(forbidden))
			.exceptionHandling(e -> e.authenticationEntryPoint(unauthenticated).accessDeniedHandler(forbidden))
			.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder(12);
	}

	private static void write(JsonMapper json, HttpServletResponse response, ErrorCode code, String message)
			throws IOException {
		response.setStatus(code.status().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		json.writeValue(response.getOutputStream(), ApiError.of(code, message));
	}

}
