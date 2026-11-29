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

@Configuration
public class SecurityConfig {

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
		http
			// CSRF tokens are disabled because the API is called by a same-origin page and the
			// session cookie is SameSite=Strict (see application.properties).
			.csrf(csrf -> csrf.disable())
			.authorizeHttpRequests(a -> a
				.requestMatchers("/login.html", "/login", "/error", "/css/**").permitAll()
				// Public customer booking page and its API
				.requestMatchers("/book.html", "/js/book.js", "/api/public/**").permitAll()
				.requestMatchers("/api/users/**", "/api/dashboard").hasRole("ADMIN")
				.requestMatchers(HttpMethod.DELETE, "/api/repairs/*/parts/*").hasAnyRole("ADMIN", "TECHNICIAN")
				.requestMatchers(HttpMethod.DELETE, "/api/**").hasRole("ADMIN")
				.requestMatchers(HttpMethod.POST, "/api/repairs/*/payments").hasAnyRole("ADMIN", "FRONTDESK")
				.requestMatchers(HttpMethod.POST, "/api/repairs/*/parts").hasAnyRole("ADMIN", "TECHNICIAN")
				.requestMatchers(HttpMethod.POST, "/api/appointments/**").hasAnyRole("ADMIN", "FRONTDESK")
				.requestMatchers(HttpMethod.PATCH, "/api/appointments/**").hasAnyRole("ADMIN", "FRONTDESK")
				.requestMatchers(HttpMethod.POST, "/api/parts/**").hasAnyRole("ADMIN", "TECHNICIAN")
				.requestMatchers(HttpMethod.PUT, "/api/parts/**").hasAnyRole("ADMIN", "TECHNICIAN")
				.anyRequest().authenticated())
			.formLogin(f -> f
				.loginPage("/login.html")
				.loginProcessingUrl("/login")
				.defaultSuccessUrl("/", true)
				.failureUrl("/login.html?error"))
			.logout(l -> l.logoutUrl("/logout").logoutSuccessUrl("/login.html"))
			.exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
				new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
				request -> request.getRequestURI().startsWith("/api/")));
		return http.build();
	}
}
