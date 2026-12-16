package com.ekoome;

import org.springframework.boot.SpringApplication;

public class TestEkoomApplication {

	public static void main(String[] args) {
		SpringApplication.from(EkoomApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}

