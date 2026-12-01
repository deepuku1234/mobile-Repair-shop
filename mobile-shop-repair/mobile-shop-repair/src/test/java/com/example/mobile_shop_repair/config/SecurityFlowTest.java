package com.example.mobile_shop_repair.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.example.mobile_shop_repair.support.AbstractDatabaseTest;

import jakarta.servlet.http.Cookie;

@AutoConfigureMockMvc
class SecurityFlowTest extends AbstractDatabaseTest {

	@Autowired
	MockMvc mvc;

	private MockHttpServletRequestBuilder signIn(String user, String password) {
		return post("/api/login").param("username", user).param("password", password);
	}

	@Test
	void publicEndpointsNeedNoLogin() throws Exception {
		mvc.perform(get("/api/public/ping")).andExpect(status().isOk());
		mvc.perform(get("/api/public/health")).andExpect(status().isOk()).andExpect(jsonPath("$.database").value("UP"));
	}

	@Test
	void staffEndpointsRejectAnonymousUsers() throws Exception {
		mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/whatsapp-messages")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/repair-prices/models")).andExpect(status().isUnauthorized());
	}

	@Test
	void theOldSignInAddressNoLongerSignsAnyoneIn() throws Exception {
		MvcResult result = mvc.perform(post("/login").param("username", "admin").param("password", "TestAdminPass1"))
				.andReturn();

		assertThat(result.getResponse().getStatus()).isNotEqualTo(204);
		assertThat(result.getResponse().getCookie("SESSION")).isNull();
	}

	@Test
	void wrongPasswordIsRejected() throws Exception {
		mvc.perform(signIn("admin", "not-the-password")).andExpect(status().isUnauthorized());
	}

	@Test
	void adminCanSignInUseTheApiChangeThePasswordAndSignOut() throws Exception {
		MvcResult login = mvc.perform(signIn("admin", "TestAdminPass1")).andExpect(status().isNoContent()).andReturn();
		Cookie session = login.getResponse().getCookie("SESSION");
		assertThat(session).as("session cookie").isNotNull();

		mvc.perform(get("/api/me").cookie(session)).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
		mvc.perform(get("/api/whatsapp-messages").cookie(session)).andExpect(status().isOk());

		// wrong current password
		mvc.perform(post("/api/me/password").cookie(session).contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"nope\",\"newPassword\":\"BrandNewPass99\"}"))
				.andExpect(status().isBadRequest());
		// too short
		mvc.perform(post("/api/me/password").cookie(session).contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"TestAdminPass1\",\"newPassword\":\"short\"}"))
				.andExpect(status().isBadRequest());
		// success
		mvc.perform(post("/api/me/password").cookie(session).contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"TestAdminPass1\",\"newPassword\":\"BrandNewPass99\"}"))
				.andExpect(status().isNoContent());

		mvc.perform(signIn("admin", "TestAdminPass1")).andExpect(status().isUnauthorized());
		mvc.perform(signIn("admin", "BrandNewPass99")).andExpect(status().isNoContent());

		mvc.perform(post("/api/logout").cookie(session)).andExpect(status().isNoContent());
		mvc.perform(get("/api/me").cookie(session)).andExpect(status().isUnauthorized());
	}

	@Test
	void repeatedSignInAttemptsAreThrottled() throws Exception {
		for (int i = 0; i < LoginThrottleFilter.MAX_PER_ADDRESS_AND_USER; i++) {
			mvc.perform(signIn("someone-else", "wrong-" + i)).andExpect(status().isUnauthorized());
		}
		mvc.perform(signIn("someone-else", "wrong-again"))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.error").exists());
	}
}
