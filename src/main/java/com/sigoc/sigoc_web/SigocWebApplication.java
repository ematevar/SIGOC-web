package com.sigoc.sigoc_web;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;

@EntityScan(basePackages = {"com.sigoc.sigoc_web.modules", "com.sigoc.sigoc_web.support"})
@SpringBootApplication
public class SigocWebApplication {

	public static void main(String[] args) {
		SpringApplication.run(SigocWebApplication.class, args);
	}

}
