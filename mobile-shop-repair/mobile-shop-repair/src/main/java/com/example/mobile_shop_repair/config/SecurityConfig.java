package com.example.mobile_shop_repair.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.example.mobile_shop_repair.service.RateLimiter;

@Configuration
public class SecurityConfig {

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	SecurityFilterChain filterChain(HttpSecurity http, RateLimiter rateLimiter) throws Exception {
		http
			// Not a bean on purpose: a Filter bean would also be registered with the servlet container.
			.addFilterBefore(new LoginThrottleFilter(rateLimiter), UsernamePasswordAuthenticationFilter.class)
			// CSRF tokens are disabled because the API is called by a same-origin page and the
			// session cookie is SameSite=Strict (see application.properties).
			.csrf(csrf -> csrf.disable())
			.authorizeHttpRequests(a -> a
				// Sign in and out live under /api so that a UI hosted elsewhere needs only one proxy rule (/api/*).
				// GET /login is the React sign-in page.
				.requestMatchers("/login", "/error", "/api/login", "/api/logout").permitAll()
				// The React app (hello-world): its HTML shell and built files are public. The pages
				// are only a shell; every piece of data still comes from /api/**, which is protected.
				.requestMatchers(HttpMethod.GET, "/", "/index.html", "/assets/**", "/book", "/cancel", "/shop",
						"/staff", "/staff/*", "/invoice/*").permitAll()
				// Public customer APIs (repair booking, second-hand phone shop)
				.requestMatchers("/api/public/**").permitAll()
				.requestMatchers("/api/users/**", "/api/dashboard", "/api/repair-prices/**",
						"/api/whatsapp-messages/**").hasRole("ADMIN")
				.requestMatchers(HttpMethod.DELETE, "/api/repairs/*/parts/*").hasAnyRole("ADMIN", "TECHNICIAN")
				// Deleting a photo is routine front-desk work, unlike deleting a whole record
				.requestMatchers(HttpMethod.DELETE, "/api/used-phone-photos/*").hasAnyRole("ADMIN", "FRONTDESK")
				.requestMatchers(HttpMethod.DELETE, "/api/**").hasRole("ADMIN")
				.requestMatchers(HttpMethod.POST, "/api/repairs/*/payments").hasAnyRole("ADMIN", "FRONTDESK")
				.requestMatchers(HttpMethod.POST, "/api/repairs/*/parts").hasAnyRole("ADMIN", "TECHNICIAN")
				.requestMatchers(HttpMethod.POST, "/api/appointments/**").hasAnyRole("ADMIN", "FRONTDESK")
				.requestMatchers(HttpMethod.PATCH, "/api/appointments/**").hasAnyRole("ADMIN", "FRONTDESK")
				// Second-hand marketplace: front desk handles buying and selling
				.requestMatchers(HttpMethod.POST, "/api/used-phones/**", "/api/sell-requests/**")
					.hasAnyRole("ADMIN", "FRONTDESK")
				.requestMatchers(HttpMethod.PUT, "/api/used-phones/**").hasAnyRole("ADMIN", "FRONTDESK")
				.requestMatchers(HttpMethod.PATCH, "/api/used-phones/**", "/api/buy-enquiries/**")
					.hasAnyRole("ADMIN", "FRONTDESK")
				.requestMatchers(HttpMethod.POST, "/api/parts/**").hasAnyRole("ADMIN", "TECHNICIAN")
				.requestMatchers(HttpMethod.PUT, "/api/parts/**").hasAnyRole("ADMIN", "TECHNICIAN")
				.anyRequest().authenticated())
			// The React login page posts here with fetch, so answer with a plain status code
			// instead of redirecting to an HTML page.
			.formLogin(f -> f
				.loginPage("/login")
				.loginProcessingUrl("/api/login")
				.successHandler((request, response, auth) -> response.setStatus(HttpStatus.NO_CONTENT.value()))
				.failureHandler((request, response, ex) -> response.setStatus(HttpStatus.UNAUTHORIZED.value())))
			.logout(l -> l.logoutUrl("/api/logout")
				.logoutSuccessHandler((request, response, auth) -> response.setStatus(HttpStatus.NO_CONTENT.value())))
			.exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
				new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
				request -> request.getRequestURI().startsWith("/api/")));
		return http.build();
	}
}
