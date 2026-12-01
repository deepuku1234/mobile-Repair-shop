package com.example.mobile_shop_repair.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

/**
 * The WhatsApp settings in application.properties are what the live app uses when the hosting platform
 * does not override them, so they must match the campaigns that really exist in AiSensy. A campaign name
 * that does not exist fails with "Campaign does not exist", and sending variables to a template that has
 * none is rejected too.
 */
class ShippedWhatsAppSettingsTest {

	private static WhatsAppProperties shipped() throws Exception {
		Properties file = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application.properties"));
		return new Binder(new MapConfigurationPropertySource(file)).bind("app.whatsapp", WhatsAppProperties.class).get();
	}

	@Test
	void confirmationUsesTheLiveCampaignWithNoVariables() throws Exception {
		WhatsAppProperties props = shipped();

		assertThat(props.confirmationTemplate()).isEqualTo("MobileRepairNotification");
		assertThat(props.confirmationParams()).allSatisfy(p -> assertThat(p).isBlank());
	}

	@Test
	void cancellationMessageIsOffUntilACampaignExists() throws Exception {
		assertThat(shipped().cancellationTemplate()).isBlank();
	}
}
