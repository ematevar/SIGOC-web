package com.sigoc.sigoc_web;

import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.sigoc.sigoc_web.infrastructure.MySqlPropiedadesPrueba;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@org.springframework.test.annotation.DirtiesContext(classMode=org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@Testcontainers
class SigocWebApplicationTests {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36").withDatabaseName("sigocwebapplicationtests").withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r) { MySqlPropiedadesPrueba.registrar(r, MYSQL); }


	@Test
	void contextLoads() {
	}

}
