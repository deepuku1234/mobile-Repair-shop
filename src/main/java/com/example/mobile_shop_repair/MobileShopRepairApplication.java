package com.example.mobile_shop_repair;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MobileShopRepairApplication {

	public static void main(String[] args) {
		SpringApplication.run(MobileShopRepairApplication.class, args);
	}

}
