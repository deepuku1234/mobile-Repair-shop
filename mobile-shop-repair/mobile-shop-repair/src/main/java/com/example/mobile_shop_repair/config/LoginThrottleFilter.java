package com.example.mobile_shop_repair.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import com.example.mobile_shop_repair.service.RateLimiter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Slows down password guessing on the sign-in endpoint, counting every attempt (not only failures).
 *
 * <p>The main limit is per username, independent of the caller's address: behind a CDN or proxy the
 * client address can change from request to request (so an address-only limit never trips), and the
 * point is to protect each account. A looser per-address limit is a secondary guard for one client
 * hammering many usernames. The client address is only as trustworthy as the proxy setup
 * (server.forward-headers-strategy); the per-username limit does not depend on it.
 */
public class LoginThrottleFilter extends OncePerRequestFilter {

	static final String LOGIN_PATH = "/api/login";
	static final int MAX_PER_ADDRESS = 30;
	static final int MAX_PER_USER = 8;
	static final Duration WINDOW = Duration.ofMinutes(15);

	private final RateLimiter limiter;

	public LoginThrottleFilter(RateLimiter limiter) {
		this.limiter = limiter;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !("POST".equals(request.getMethod()) && LOGIN_PATH.equals(request.getRequestURI()));
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String address = request.getRemoteAddr();
		String user = request.getParameter("username");
		user = user == null ? "" : user.trim().toLowerCase(Locale.ROOT);
		if (user.length() > 100) {
			user = user.substring(0, 100);
		}
		// Per username first: this is the real protection and does not depend on the client address.
		boolean allowed = limiter.tryAcquire("login-user:" + user, MAX_PER_USER, WINDOW)
				&& limiter.tryAcquire("login-ip:" + address, MAX_PER_ADDRESS, WINDOW);
		if (!allowed) {
			response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
			response.setHeader("Retry-After", String.valueOf(WINDOW.toSeconds()));
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			response.setCharacterEncoding(StandardCharsets.UTF_8.name());
			response.getWriter().write("{\"error\":\"Too many sign-in attempts. Please wait 15 minutes and try again.\"}");
			return;
		}
		chain.doFilter(request, response);
	}
}
