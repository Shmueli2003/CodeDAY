package com.codeday.rooms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class StudyRoomsApplication {

	public static void main(String[] args) {
		SpringApplication.run(StudyRoomsApplication.class, args);
	}
}
