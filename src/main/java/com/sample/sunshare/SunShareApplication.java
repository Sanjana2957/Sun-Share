package com.sample.sunshare;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SunShareApplication {

	public static void main(String[] args) {
		SpringApplication.run(SunShareApplication.class, args);
	}

}
