package com.sigoc.sigoc_web.infrastructure;

import com.sigoc.sigoc_web.domain.models.RolSistema;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarPartidaUseCase;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarObraUseCase;
import com.sigoc.sigoc_web.shared.kernel.exceptions.AccesoDenegadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.time.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CronogramaPartidasMySqlIT {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36").withDatabaseName("cronograma");
    @DynamicPropertySource static void propiedades(DynamicPropertyRegistry r) {MySqlPropiedadesPrueba.registrar(r, MYSQL);}
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired GestionarPartidaUseCase partidas;
    @Autowired GestionarObraUseCase obras;
    private final UsuarioSesion residente = new UsuarioSesion(2, "residente", "Residente", RolSistema.RESIDENTE, false);
    private final UsuarioSesion gerente = new UsuarioSesion(5, "gerente", "Gerente", RolSistema.GERENTE, false);
    private final UsuarioSesion contador = new UsuarioSesion(4, "contador", "Contador", RolSistema.CONTADOR, false);
    private LocalDate inicio, fin;

    @BeforeEach void preparar() {
        MySqlLineaBaseDatos.reiniciar(jdbc, clock);
        inicio = LocalDate.now(clock).minusDays(2);
        fin = inicio.plusDays(5);
    }

    @Test void persisteFechasReprogramaYConservaHistoriaAuditada() {
        assertNull(partidas.listar(residente, 100).getFirst().getFechaInicioPlan());
        partidas.programar(residente, 200, 100, inicio, fin);
        assertEquals(inicio, partidas.listar(residente, 100).getFirst().getFechaInicioPlan());
        partidas.programar(gerente, 200, 100, inicio.plusDays(1), fin);
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='PROGRAMAR_PARTIDA' AND entidad='partida'", Integer.class));
        assertTrue(jdbc.queryForList("SELECT detalle FROM auditoria_evento WHERE accion='PROGRAMAR_PARTIDA'", String.class).stream().anyMatch(d -> d.contains(inicio + " / " + fin)));
        // Un cambio del presupuesto no debe borrar el cronograma.
        partidas.guardar(residente, 200, 100, "Partida actualizada", "m2", BigDecimal.TEN, new BigDecimal("100"));
        assertEquals(inicio.plusDays(1), partidas.listar(residente, 100).getFirst().getFechaInicioPlan());
    }

    @Test void exigePermisoObraOperableYRangoValidoSinCambiarDatos() {
        assertThrows(AccesoDenegadoException.class, () -> partidas.programar(contador, 200, 100, inicio, fin));
        assertThrows(ReglaNegocioException.class, () -> partidas.programar(residente, 200, 100, fin, inicio));
        assertThrows(ReglaNegocioException.class, () -> partidas.programar(residente, 200, 100, inicio, null));
        assertThrows(ReglaNegocioException.class, () -> partidas.programar(residente, 200, 100, inicio.minusYears(1), fin));
        assertNull(partidas.listar(residente, 100).getFirst().getFechaInicioPlan());
        obras.cerrar(gerente, 100);
        assertThrows(ReglaNegocioException.class, () -> partidas.programar(residente, 200, 100, inicio, fin));
    }

    @Test void impideAcortarObraSobrePartidasProgramadas() {
        partidas.programar(residente, 200, 100, inicio, fin);
        assertThrows(ReglaNegocioException.class, () -> obras.guardar(gerente, 100, null,
                "Obra", "Cliente", "Lima", new BigDecimal("1000"), inicio, inicio.plusDays(1), "En Ejecución"));
        assertEquals(fin, partidas.listar(residente, 100).getFirst().getFechaFinPlan());
    }

    @Test void esquemaRechazaRangosIncompletosEInvertidos() {
        var incompleto = assertThrows(UncategorizedSQLException.class, () -> jdbc.update("UPDATE partida SET fecha_inicio_plan='2026-12-07' WHERE id_partida=200"));
        assertEquals(3819, incompleto.getSQLException().getErrorCode());
        var invertido = assertThrows(UncategorizedSQLException.class, () -> jdbc.update("UPDATE partida SET fecha_inicio_plan='2026-12-08',fecha_fin_plan='2026-12-07' WHERE id_partida=200"));
        assertEquals(3819, invertido.getSQLException().getErrorCode());
        partidas.programar(residente, 200, 100, inicio, inicio);
        assertEquals(inicio, partidas.listar(residente, 100).getFirst().getFechaFinPlan());
    }
}
