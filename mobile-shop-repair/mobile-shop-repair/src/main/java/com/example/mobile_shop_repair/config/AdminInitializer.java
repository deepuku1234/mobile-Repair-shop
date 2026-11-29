package com.example.mobile_shop_repair.config;

import java.security.SecureRandom;
import java.util.Base64;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.example.mobile_shop_repair.service.UserService;

/** Creates the first admin account when the database has no users. */
@Component
public class AdminInitializer implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

	private final UserService users;
	private final String configuredPassword;

	public AdminInitializer(UserService users, @Value("${app.admin.password:}") String configuredPassword) {
		this.users = users;
		this.configuredPassword = configuredPassword;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (users.hasUsers()) {
			return;
		}
		boolean generated = configuredPassword == null || configuredPassword.isBlank();
		String password = generated ? randomPassword() : configuredPassword;
		users.create("admin", password, "ADMIN");
		if (generated) {
			log.warn("Created initial user 'admin' with generated password: {}", password);
		}
		else {
			log.info("Created initial user 'admin' with the configured password");
		}
	}

	private String randomPassword() {
		byte[] bytes = new byte[12];
		new SecureRandom().nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}
}
