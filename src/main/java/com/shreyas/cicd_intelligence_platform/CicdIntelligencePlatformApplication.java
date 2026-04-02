package com.shreyas.cicd_intelligence_platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import java.util.TimeZone;

@SpringBootApplication
public class CicdIntelligencePlatformApplication {

	public static void main(String[] args) {
		TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
		SpringApplication.run(CicdIntelligencePlatformApplication.class, args);
	}
}

//username: testuser
//password: pass123