package com.sigoc.sigoc_web.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers(disabledWithoutDocker = true)
class MigracionBiometriaMySqlIT {

    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36");

    @Test void migracionEsRepetibleYConservaAsistenciasPrevias() throws Exception {
        var fuente = new SingleConnectionDataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword(), true);
        try {
            var jdbc = new JdbcTemplate(fuente);
            // Solo las columnas que la migracion usa, sobre una base efimera.
            jdbc.execute("CREATE TABLE empleado (id_empleado INT AUTO_INCREMENT PRIMARY KEY) ENGINE=InnoDB");
            jdbc.execute("CREATE TABLE asistencia (id_asistencia INT AUTO_INCREMENT PRIMARY KEY, hora_salida TIME NULL)");
            jdbc.update("INSERT INTO asistencia(hora_salida) VALUES (NULL), ('17:00:00')");

            var script = new FileSystemResource("sql/sigoc_web_migracion_v5_biometria.sql");
            ScriptUtils.executeSqlScript(fuente.getConnection(), script);
            ScriptUtils.executeSqlScript(fuente.getConnection(), script);

            var filas = jdbc.queryForList(
                    "SELECT metodo_entrada, metodo_salida, confianza_entrada FROM asistencia ORDER BY id_asistencia");
            assertEquals(2, filas.size());
            assertEquals("MANUAL", filas.get(0).get("metodo_entrada"));
            assertNull(filas.get(0).get("metodo_salida"));
            assertEquals("MANUAL", filas.get(1).get("metodo_salida"));
            assertNull(filas.get(1).get("confianza_entrada"));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM plantilla_facial", Integer.class));
        } finally {
            fuente.destroy();
        }
    }
}
