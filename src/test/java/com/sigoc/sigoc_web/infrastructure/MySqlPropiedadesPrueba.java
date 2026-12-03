package com.sigoc.sigoc_web.infrastructure;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.MySQLContainer;

/** Propiedades Spring comunes de las pruebas de integracion sobre MySQL efimero. */
public final class MySqlPropiedadesPrueba {
    private MySqlPropiedadesPrueba() {}

    public static void registrar(DynamicPropertyRegistry r, MySQLContainer<?> mysql) {
        r.add("spring.flyway.url", mysql::getJdbcUrl);
        r.add("spring.flyway.user", mysql::getUsername);
        r.add("spring.flyway.password", mysql::getPassword);
        r.add("spring.datasource.url", mysql::getJdbcUrl);
        r.add("spring.datasource.username", mysql::getUsername);
        r.add("spring.datasource.password", mysql::getPassword);
        r.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        r.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.MySQLDialect");
        r.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }
}
