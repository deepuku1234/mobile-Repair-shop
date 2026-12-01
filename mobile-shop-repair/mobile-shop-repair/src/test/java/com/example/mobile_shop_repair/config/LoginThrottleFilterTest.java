package com.example.mobile_shop_repair.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.example.mobile_shop_repair.service.RateLimiter;

class LoginThrottleFilterTest {

	private final LoginThrottleFilter filter = new LoginThrottleFilter(new RateLimiter());

	private int signIn(String address, String user) throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/login");
		request.setRemoteAddr(address);
		request.setParameter("username", user);
		MockHttpServletResponse response = new MockHttpServletResponse();
		filter.doFilter(request, response, new MockFilterChain());
		return response.getStatus();
	}

	@Test
	void blocksRepeatedAttemptsForOneUserFromOneAddress() throws Exception {
		for (int i = 0; i < LoginThrottleFilter.MAX_PER_ADDRESS_AND_USER; i++) {
			assertThat(signIn("10.0.0.1", "admin")).isEqualTo(200);
		}
		assertThat(signIn("10.0.0.1", "admin")).isEqualTo(429);
	}

	@Test
	void usernameCaseDoesNotBypassTheLimit() throws Exception {
		for (int i = 0; i < LoginThrottleFilter.MAX_PER_ADDRESS_AND_USER; i++) {
			signIn("10.0.0.2", "Admin");
		}
		assertThat(signIn("10.0.0.2", "ADMIN")).isEqualTo(429);
	}

	@Test
	void otherUsersAndAddressesAreNotLockedOut() throws Exception {
		for (int i = 0; i < LoginThrottleFilter.MAX_PER_ADDRESS_AND_USER + 2; i++) {
			signIn("10.0.0.3", "admin");
		}
		assertThat(signIn("10.0.0.3", "technician")).isEqualTo(200);
		assertThat(signIn("10.0.0.4", "admin")).isEqualTo(200);
	}

	@Test
	void anAddressTryingManyUsernamesIsBlocked() throws Exception {
		int status = 200;
		for (int i = 0; i <= LoginThrottleFilter.MAX_PER_ADDRESS; i++) {
			status = signIn("10.0.0.5", "user" + i);
		}
		assertThat(status).isEqualTo(429);
	}

	@Test
	void otherRequestsAreNotCounted() throws Exception {
		for (int i = 0; i < 50; i++) {
			MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/ping");
			request.setRemoteAddr("10.0.0.6");
			MockHttpServletResponse response = new MockHttpServletResponse();
			filter.doFilter(request, response, new MockFilterChain());
			assertThat(response.getStatus()).isEqualTo(200);
		}
	}
}
