package com.homeguard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.homeguard.common.web.RateLimiter;
import com.jayway.jsonpath.JsonPath;

import tools.jackson.databind.json.JsonMapper;

/** Drives the API over HTTP, starting every test with no users or households. */
@IntegrationTest
public abstract class ApiTest {

	protected static final String PASSWORD = "correct horse battery";

	public record Account(long id, String accessToken, String refreshToken) {
	}

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected JdbcTemplate jdbc;

	@Autowired
	protected MutableClock clock;

	@Autowired
	private JsonMapper json;

	@Autowired
	private RateLimiter limiter;

	@BeforeEach
	void cleanState() {
		clock.reset();
		limiter.reset();
		jdbc.execute((ConnectionCallback<Void>) connection -> {
			try (var statement = connection.createStatement()) {
				statement.execute("SET FOREIGN_KEY_CHECKS = 0");
				for (String table : List.of("activity_audit_logs", "reminder_deliveries", "reminder_rules",
						"activities", "vacation_plans", "checklist_responses", "checklist_sessions",
						"notification_preferences", "notification_devices", "invitations", "household_members",
						"households", "password_reset_codes", "refresh_tokens", "users")) {
					statement.execute("DELETE FROM " + table);
				}
				for (String table : List.of("checklist_items", "checklists", "activity_templates")) {
					statement.execute("DELETE FROM " + table + " WHERE household_id IS NOT NULL");
				}
				statement.execute("SET FOREIGN_KEY_CHECKS = 1");
			}
			return null;
		});
	}

	protected ResultActions call(HttpMethod method, String path, Account as, Object body) throws Exception {
		MockHttpServletRequestBuilder builder = request(method, "/api/v1" + path);
		if (as != null) {
			builder.header("Authorization", "Bearer " + as.accessToken());
		}
		if (body != null) {
			builder.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
		}
		return mvc.perform(builder);
	}

	protected ResultActions get(String path, Account as) throws Exception {
		return call(HttpMethod.GET, path, as, null);
	}

	protected ResultActions post(String path, Account as, Object body) throws Exception {
		return call(HttpMethod.POST, path, as, body);
	}

	protected ResultActions put(String path, Account as, Object body) throws Exception {
		return call(HttpMethod.PUT, path, as, body);
	}

	protected ResultActions delete(String path, Account as) throws Exception {
		return call(HttpMethod.DELETE, path, as, null);
	}

	protected static <T> T read(ResultActions result, String path) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
	}

	protected static long readId(ResultActions result, String path) throws Exception {
		return ApiTest.<Number>read(result, path).longValue();
	}

	protected static Map<String, Object> registration(String name, String accessCode) {
		return Map.of("name", name, "email", name.toLowerCase() + "@example.com", "password", PASSWORD, "accessCode",
				accessCode, "timezone", "Asia/Kolkata");
	}

	protected Account register(String name, String accessCode) throws Exception {
		return account(post("/auth/register", null, registration(name, accessCode)));
	}

	protected static Account account(ResultActions result) throws Exception {
		return new Account(readId(result, "$.data.user.id"), read(result, "$.data.accessToken"),
				read(result, "$.data.refreshToken"));
	}

	/** The first account, which registers with the setup code. */
	protected Account firstAccount(String name) throws Exception {
		return register(name, "test-setup-code");
	}

	protected long createHousehold(Account owner, String name) throws Exception {
		return readId(post("/households", owner, Map.of("name", name)), "$.data.id");
	}

	protected String invite(Account by, long household, String role) throws Exception {
		return read(post("/households/" + household + "/invite", by, Map.of("role", role)), "$.data.code");
	}

	/** Registers a new person straight into the household. */
	protected Account joinAs(String name, Account inviter, long household, String role) throws Exception {
		return register(name, invite(inviter, household, role));
	}

}
