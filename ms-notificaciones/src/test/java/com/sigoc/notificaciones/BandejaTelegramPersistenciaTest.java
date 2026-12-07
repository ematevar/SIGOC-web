package com.sigoc.notificaciones;

import com.sigoc.notificaciones.application.port.BandejaTelegramPort.Comando;
import com.sigoc.notificaciones.application.port.BandejaTelegramPort.Mensaje;
import com.sigoc.notificaciones.infrastructure.persistence.BandejaTelegramJdbc;
import com.sigoc.notificaciones.infrastructure.persistence.RepositorioJdbc;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BandejaTelegramPersistenciaTest {
    @TempDir Path directorio;

    @Test
    void actualizaV1SinPerderDatosYRecuperaLaBandejaDesdeDisco() {
        String url = "jdbc:h2:file:" + directorio.resolve("notificaciones").toAbsolutePath()
                .toString().replace('\\', '/') + ";DB_CLOSE_ON_EXIT=FALSE";
        var ds = new DriverManagerDataSource(url, "sa", "");
        var jdbc = new JdbcTemplate(ds);
        Flyway.configure().dataSource(ds).target("1").load().migrate();
        jdbc.update("INSERT INTO vinculo(sujeto,chat_id) VALUES ('usuario:7',100)");
        jdbc.update("INSERT INTO envio(sujeto,clave,texto,estado,intentos,proximo_intento,creado) "
                + "VALUES ('usuario:7','prueba','aviso','PENDIENTE',0,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");

        Flyway.configure().dataSource(ds).load().migrate();
        assertEquals(100L, jdbc.queryForObject("SELECT chat_id FROM vinculo", Long.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM envio", Integer.class));
        var bandeja = new BandejaTelegramJdbc(jdbc, Clock.systemUTC());
        var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        tx.executeWithoutResult(s -> bandeja.guardar(List.of(new Mensaje(42, 100, Comando.DESVINCULAR, null))));
        long idEnvio = jdbc.queryForObject("SELECT id FROM envio", Long.class);
        assertTrue(new RepositorioJdbc(jdbc).reservarIntento(idEnvio, 0, Instant.now(), Instant.now().plusSeconds(120)));
        jdbc.execute("SHUTDOWN");

        var nuevoDs = new DriverManagerDataSource(url, "sa", "");
        var nuevoJdbc = new JdbcTemplate(nuevoDs);
        var reiniciada = new BandejaTelegramJdbc(nuevoJdbc, Clock.systemUTC());
        assertEquals(43, reiniciada.siguiente());
        assertEquals(1, nuevoJdbc.queryForObject("SELECT intentos FROM envio", Integer.class));
        assertTrue(new RepositorioJdbc(nuevoJdbc).pendientes(Instant.now(), 20).isEmpty());
        assertEquals(Comando.DESVINCULAR, reiniciada.primero().orElseThrow().mensaje().comando());
        new TransactionTemplate(new DataSourceTransactionManager(nuevoDs)).executeWithoutResult(s ->
                reiniciada.guardar(List.of(new Mensaje(42, 100, Comando.DESVINCULAR, null))));
        assertEquals(1, nuevoJdbc.queryForObject("SELECT COUNT(*) FROM telegram_entrada", Integer.class));
        nuevoJdbc.execute("SHUTDOWN");
    }
}
