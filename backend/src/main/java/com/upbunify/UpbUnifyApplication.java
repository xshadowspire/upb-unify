package com.upbunify;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class UpbUnifyApplication {

	public static void main(String[] args) {
		SpringApplication.run(UpbUnifyApplication.class, args);
	}

}
