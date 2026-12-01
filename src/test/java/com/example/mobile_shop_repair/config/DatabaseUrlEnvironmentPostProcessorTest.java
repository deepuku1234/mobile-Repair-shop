package com.example.mobile_shop_repair.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class DatabaseUrlEnvironmentPostProcessorTest {

	private final DatabaseUrlEnvironmentPostProcessor processor = new DatabaseUrlEnvironmentPostProcessor();

	private MockEnvironment run(MockEnvironment env) {
		processor.postProcessEnvironment(env, null);
		return env;
	}

	@Test
	void convertsNeonStyleUrlAndExtractsCredentials() {
		MockEnvironment env = run(new MockEnvironment().withProperty("spring.datasource.url",
				"postgresql://neondb_owner:s3cret@ep-aged-tooth-pooler.c-5.aws.neon.tech/MobileRepair"
						+ "?sslmode=require&channel_binding=require"));

		assertThat(env.getProperty("spring.datasource.url")).isEqualTo(
				"jdbc:postgresql://ep-aged-tooth-pooler.c-5.aws.neon.tech/MobileRepair"
						+ "?sslmode=require&channelBinding=require");
		assertThat(env.getProperty("spring.datasource.username")).isEqualTo("neondb_owner");
		assertThat(env.getProperty("spring.datasource.password")).isEqualTo("s3cret");
	}

	@Test
	void pooledHostGetsADirectMigrationUrl() {
		MockEnvironment env = run(new MockEnvironment().withProperty("spring.datasource.url",
				"jdbc:postgresql://ep-aged-tooth-pooler.c-5.aws.neon.tech/MobileRepair?sslmode=require"));

		assertThat(env.getProperty("spring.datasource.url")).contains("-pooler.");
		assertThat(env.getProperty("spring.flyway.url"))
				.isEqualTo("jdbc:postgresql://ep-aged-tooth.c-5.aws.neon.tech/MobileRepair?sslmode=require");
	}

	@Test
	void migrationsGetTheCredentialsFromANeonStyleUrl() {
		MockEnvironment env = run(new MockEnvironment().withProperty("spring.datasource.url",
				"postgresql://neondb_owner:s3cret@ep-aged-tooth-pooler.c-5.aws.neon.tech/MobileRepair?sslmode=require"));

		assertThat(env.getProperty("spring.flyway.url")).contains("//ep-aged-tooth.c-5.").doesNotContain("-pooler");
		assertThat(env.getProperty("spring.flyway.user")).isEqualTo("neondb_owner");
		assertThat(env.getProperty("spring.flyway.password")).isEqualTo("s3cret");
	}

	@Test
	void migrationsGetTheDatasourceCredentialsWhenTheyComeFromSeparateSettings() {
		MockEnvironment env = run(new MockEnvironment()
				.withProperty("spring.datasource.url", "jdbc:postgresql://ep-x-pooler.aws.neon.tech/db")
				.withProperty("spring.datasource.username", "neondb_owner")
				.withProperty("spring.datasource.password", "pw"));

		assertThat(env.getProperty("spring.flyway.user")).isEqualTo("neondb_owner");
		assertThat(env.getProperty("spring.flyway.password")).isEqualTo("pw");
	}

	@Test
	void anExplicitMigrationLoginIsNotOverwritten() {
		MockEnvironment env = run(new MockEnvironment()
				.withProperty("spring.datasource.url", "jdbc:postgresql://ep-x-pooler.aws.neon.tech/db")
				.withProperty("spring.datasource.username", "app_user")
				.withProperty("spring.flyway.user", "migration_user"));

		assertThat(env.getProperty("spring.flyway.user")).isEqualTo("migration_user");
	}

	@Test
	void explicitMigrationUrlWithoutItsOwnLoginReusesTheDatasourceOne() {
		MockEnvironment env = run(new MockEnvironment()
				.withProperty("spring.datasource.url", "jdbc:postgresql://localhost/db")
				.withProperty("spring.datasource.username", "app_user")
				.withProperty("spring.datasource.password", "pw")
				.withProperty("spring.flyway.url", "jdbc:postgresql://localhost/db"));

		assertThat(env.getProperty("spring.flyway.user")).isEqualTo("app_user");
		assertThat(env.getProperty("spring.flyway.password")).isEqualTo("pw");
	}

	@Test
	void explicitMigrationUrlIsKept() {
		MockEnvironment env = run(new MockEnvironment()
				.withProperty("spring.datasource.url", "jdbc:postgresql://host-pooler.x/db")
				.withProperty("spring.flyway.url", "jdbc:postgresql://other/db"));

		assertThat(env.getProperty("spring.flyway.url")).isEqualTo("jdbc:postgresql://other/db");
	}

	@Test
	void jdbcUrlOnAPlainHostIsLeftAlone() {
		MockEnvironment env = run(new MockEnvironment()
				.withProperty("spring.datasource.url", "jdbc:postgresql://localhost:5432/MobileRepair")
				.withProperty("spring.flyway.url", ""));

		assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://localhost:5432/MobileRepair");
		assertThat(env.getProperty("spring.flyway.url")).isEmpty();
		assertThat(env.getProperty("spring.datasource.username")).isNull();
	}

	@Test
	void urlWithoutCredentialsKeepsConfiguredOnes() {
		MockEnvironment env = run(new MockEnvironment()
				.withProperty("spring.datasource.url", "postgres://localhost:5433/db")
				.withProperty("spring.datasource.username", "from-env"));

		assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://localhost:5433/db");
		assertThat(env.getProperty("spring.datasource.username")).isEqualTo("from-env");
	}
}
