package com.example.mobile_shop_repair.support;

import org.springframework.boot.test.context.SpringBootTest;

/**
 * Base class for tests that start the whole application against a real PostgreSQL, with WhatsApp pointed
 * at a local fake server. All subclasses share one application context and one database.
 *
 * <p>The database settings are passed as system properties, not with a dynamic property source, because
 * the startup code that prepares the database URL runs before such sources exist.
 */
@SpringBootTest(properties = {
		// application-local.properties (real keys and passwords) is on the classpath on a developer machine and
		// cannot be switched off from here, so every setting the tests depend on is pinned below.
		"app.admin.password=TestAdminPass1",
		// Verification codes are off for the general tests, even if a developer switched them on locally.
		"app.otp.required=false",
		"app.whatsapp.enabled=true",
		"app.whatsapp.provider=aisensy",
		"app.whatsapp.api-key=test-key",
		"app.whatsapp.confirmation-template=appointment_confirmation",
		"app.whatsapp.confirmation-params=name,date,time,id",
		"app.whatsapp.cancellation-template=appointment_cancelled",
		"app.whatsapp.cancellation-params=name,date,time",
		"app.whatsapp.max-attempts=3",
		"app.whatsapp.retry-delay-ms=20" })
public abstract class AbstractDatabaseTest {

	protected static final FakeWhatsAppServer WHATSAPP = new FakeWhatsAppServer();

	static {
		String url = TestDatabase.jdbcUrl(TestDatabase.createDatabase());
		System.setProperty("spring.datasource.url", url);
		System.setProperty("spring.datasource.username", TestDatabase.username());
		System.setProperty("spring.datasource.password", TestDatabase.password());
		// Run the migrations over their own URL, as happens on Neon with the direct host. No Flyway login is
		// given here on purpose: the app must hand it the datasource one.
		System.setProperty("spring.flyway.url", url);
		System.setProperty("app.whatsapp.base-url", WHATSAPP.baseUrl());
	}
}
