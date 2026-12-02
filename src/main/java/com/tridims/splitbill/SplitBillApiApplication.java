package com.tridims.splitbill;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SplitBillApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(SplitBillApiApplication.class, args);
	}

}
