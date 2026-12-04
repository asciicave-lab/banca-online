package com.bancalab.core;

import org.springframework.boot.SpringApplication;

public class TestCoreBancarioApplication {

	public static void main(String[] args) {
		SpringApplication.from(CoreBancarioApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
