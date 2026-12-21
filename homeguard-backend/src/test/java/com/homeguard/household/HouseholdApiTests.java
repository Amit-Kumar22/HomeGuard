package com.homeguard.household;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import com.homeguard.ApiTest;

class HouseholdApiTests extends ApiTest {

	Account owner;

	long home;

	@BeforeEach
	void household() throws Exception {
		owner = firstAccount("Amit");
		home = createHousehold(owner, "Our home");
	}

	@Test
	void creatorIsOwnerAndInvitedPersonJoinsOnRegistration() throws Exception {
		Account member = joinAs("Priya", owner, home, "MEMBER");
		get("/households", member).andExpect(jsonPath("$.data[0].name").value("Our home"))
			.andExpect(jsonPath("$.data[0].myRole").value("MEMBER"));
		get(path("/members"), member).andExpect(jsonPath("$.data.length()").value(2))
			.andExpect(jsonPath("$.data[0].role").value("OWNER"));
	}

	@Test
	void outsidersGetNotFoundOnEveryHouseholdRoute() throws Exception {
		Account outsider = outsider();
		record Route(HttpMethod method, String path, Object body) {
		}
		for (Route route : new Route[] { new Route(HttpMethod.GET, "", null),
				new Route(HttpMethod.GET, "/members", null), new Route(HttpMethod.GET, "/invitations", null),
				new Route(HttpMethod.POST, "/invite", Map.of("role", "MEMBER")),
				new Route(HttpMethod.DELETE, "/invitations/1", null),
				new Route(HttpMethod.DELETE, "/members/" + owner.id(), null),
				new Route(HttpMethod.PUT, "/members/" + owner.id() + "/role", Map.of("role", "MEMBER")),
				new Route(HttpMethod.POST, "/leave", null) }) {
			assertThat(call(route.method(), path(route.path()), outsider, route.body()).andReturn()
				.getResponse()
				.getStatus()).as(route.toString()).isEqualTo(404);
		}
		get("/households", outsider).andExpect(jsonPath("$.data[?(@.id == " + home + ")]").isEmpty());
	}

	@Test
	void membersCannotAdminister() throws Exception {
		Account member = joinAs("Priya", owner, home, "MEMBER");
		post(path("/invite"), member, Map.of("role", "MEMBER")).andExpect(status().isForbidden());
		get(path("/invitations"), member).andExpect(status().isForbidden());
		delete(path("/members/" + owner.id()), member).andExpect(status().isForbidden());
		put(path("/members/" + member.id() + "/role"), member, Map.of("role", "OWNER"))
			.andExpect(status().isForbidden());
	}

	@Test
	void adminsCanManageOnlyMembers() throws Exception {
		Account admin = joinAs("Priya", owner, home, "ADMIN");
		Account member = joinAs("Ravi", admin, home, "MEMBER");
		post(path("/invite"), admin, Map.of("role", "ADMIN")).andExpect(status().isForbidden());
		delete(path("/members/" + owner.id()), admin).andExpect(status().isForbidden());
		delete(path("/members/" + member.id()), admin).andExpect(status().isNoContent());
		get(path(""), member).andExpect(status().isNotFound());
	}

	@Test
	void lastOwnerMustHandOverBeforeLeaving() throws Exception {
		Account member = joinAs("Priya", owner, home, "MEMBER");
		post(path("/leave"), owner, null).andExpect(status().isConflict());
		put(path("/members/" + owner.id() + "/role"), owner, Map.of("role", "MEMBER"))
			.andExpect(status().isConflict());
		put(path("/members/" + member.id() + "/role"), owner, Map.of("role", "OWNER")).andExpect(status().isOk());
		post(path("/leave"), owner, null).andExpect(status().isNoContent());
		get(path(""), owner).andExpect(status().isNotFound());
	}

	@Test
	void invitationIsSingleUseExpiresAndCanBeRevoked() throws Exception {
		String used = invite(owner, home, "MEMBER");
		register("Priya", used);
		post("/auth/register", null, registration("Ravi", used)).andExpect(status().isNotFound());

		String expired = invite(owner, home, "MEMBER");
		clock.advance(Duration.ofHours(49));
		post("/auth/register", null, registration("Ravi", expired)).andExpect(status().isNotFound());

		clock.reset();
		var created = post(path("/invite"), owner, Map.of("role", "MEMBER"));
		delete(path("/invitations/" + readId(created, "$.data.id")), owner).andExpect(status().isNoContent());
		post("/auth/register", null, registration("Ravi", read(created, "$.data.code")))
			.andExpect(status().isNotFound());
	}

	@Test
	void existingUserJoinsWithLooselyTypedCodeButNotTwice() throws Exception {
		Account outsider = outsider();
		String code = invite(owner, home, "MEMBER");
		String typed = code.substring(0, 5).toLowerCase() + " - " + code.substring(5);
		post("/households/join", outsider, Map.of("code", typed)).andExpect(status().isOk());
		String second = invite(owner, home, "MEMBER");
		post("/households/join", outsider, Map.of("code", second)).andExpect(status().isConflict());
		get(path("/invitations"), owner).andExpect(jsonPath("$.data.length()").value(1));
	}

	/** Someone with an account and a household of their own, but no link to {@code home}. */
	private Account outsider() throws Exception {
		long other = createHousehold(owner, "Another home");
		Account outsider = joinAs("Outsider", owner, other, "ADMIN");
		put("/households/" + other + "/members/" + outsider.id() + "/role", owner, Map.of("role", "OWNER"));
		return outsider;
	}

	private String path(String suffix) {
		return "/households/" + home + suffix;
	}

}
