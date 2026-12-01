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
 * Slows down password guessing on the sign-in endpoint. Counts every attempt (not only failures) per
 * client address, and per client address and username, so one person guessing cannot lock out a
 * colleague signing in from somewhere else.
 */
public class LoginThrottleFilter extends OncePerRequestFilter {

	static final String LOGIN_PATH = "/api/login";
	static final int MAX_PER_ADDRESS = 30;
	static final int MAX_PER_ADDRESS_AND_USER = 8;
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
		boolean allowed = limiter.tryAcquire("login-ip:" + address, MAX_PER_ADDRESS, WINDOW)
				&& limiter.tryAcquire("login-user:" + address + ":" + user, MAX_PER_ADDRESS_AND_USER, WINDOW);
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
