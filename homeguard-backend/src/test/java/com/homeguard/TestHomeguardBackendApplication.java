package com.homeguard;

import org.springframework.boot.SpringApplication;

public class TestHomeguardBackendApplication {

	public static void main(String[] args) {
		SpringApplication.from(HomeguardBackendApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
