package com.sigoc.sigoc_web.infrastructure;

import com.sigoc.sigoc_web.domain.exceptions.PagoRechazadoException;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.domain.ports.in.*;
import com.sigoc.sigoc_web.domain.ports.out.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Invoca los beans reales de CasosUsoConfig, sin una TX envolvente del test. */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TransaccionesLineaBaseMySqlIT {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase0_tx");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", MYSQL::getJdbcUrl);
        r.add("spring.datasource.username", MYSQL::getUsername);
        r.add("spring.datasource.password", MYSQL::getPassword);
        r.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        r.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.MySQLDialect");
        r.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired GestionarCompraUseCase compras;
    @Autowired GestionarPlanillaUseCase planillas;
    @Autowired GestionarCobranzaUseCase cobros;
    @Autowired ProcesarPagoTarjetaUseCase tarjetas;
    @MockitoSpyBean EgresoPort egresos;
    @MockitoSpyBean IngresoPort ingresos;
    private static final UsuarioSesion ALM = new UsuarioSesion(3,"alm","Almacen",RolSistema.ALMACENERO,false);
    private static final UsuarioSesion CONT = new UsuarioSesion(4,"cont","Contador",RolSistema.CONTADOR,false);

    @BeforeEach void datos() {
        MySqlLineaBaseDatos.reiniciar(jdbc, clock);
        MySqlLineaBaseDatos.comprobante(jdbc, clock);
    }

    @Test void falloEnEgresoRevierteCabeceraDetalleYStockDeCompra() {
        doThrow(new IllegalStateException("fallo egreso F0")).when(egresos).guardar(any());
        RuntimeException error = assertThrows(RuntimeException.class, () -> compras.registrar(ALM,400,100,300,"Factura","F0-COMPRA",
                LocalDate.now(clock).minusDays(2),new BigDecimal("2"),new BigDecimal("5")));
        assertEquals("fallo egreso F0", raiz(error).getMessage());
        assertEquals(0L, contar("compra_material"));
        assertEquals(0L, contar("detalle_compra"));
        assertEquals(0L, contar("egreso"));
        assertEquals(0, new BigDecimal("100").compareTo(jdbc.queryForObject("SELECT stock_actual FROM material WHERE id_material=300",BigDecimal.class)));
    }

    @Test void falloEnSegundoEgresoRevierteCierreYPrimerEgresoDePlanilla() {
        AtomicInteger llamadas = new AtomicInteger();
        doAnswer(i -> {
            if (llamadas.incrementAndGet() == 2) throw new IllegalStateException("segundo egreso F0");
            return i.callRealMethod();
        }).when(egresos).guardar(any());
        LocalDate fecha = LocalDate.now(clock).minusDays(2);
        RuntimeException error = assertThrows(RuntimeException.class, () -> planillas.cerrar(CONT,100,fecha,fecha));
        assertEquals("segundo egreso F0", raiz(error).getMessage());
        assertEquals(2, llamadas.get());
        assertEquals(0L, contar("cierre_planilla"));
        assertEquals(0L, contar("egreso"));
        assertEquals(2L, contar("asistencia"));
    }

    @Test void falloDespuesDeGuardarIngresoReviertePagoIngresoYEstados() {
        doAnswer(i -> { i.callRealMethod(); throw new IllegalStateException("tras ingreso F0"); }).when(ingresos).guardar(any());
        RuntimeException error = assertThrows(RuntimeException.class, () -> cobrar());
        assertEquals("tras ingreso F0", raiz(error).getMessage());
        assertEquals(0L, contar("pago"));
        assertEquals(0L, contar("ingreso"));
        assertEquals("EMITIDO", estado("comprobante"));
        assertEquals("FACTURADA", estado("valorizacion"));
    }

    @Test void pagoAprobadoConservaReferenciasCruzadasYEstados() {
        Pago pago = cobrar();
        assertEquals(1L, contar("pago")); assertEquals(1L, contar("ingreso"));
        assertEquals(pago.getIdPago(), jdbc.queryForObject("SELECT id_pago FROM ingreso",Integer.class));
        assertEquals(pago.getIdIngresoGenerado(), jdbc.queryForObject("SELECT id_ingreso FROM ingreso",Integer.class));
        assertEquals("PAGADO", estado("comprobante")); assertEquals("PAGADA", estado("valorizacion"));
    }

    @Test void rechazoDeTarjetaSeConfirmaAunqueSePropagueLaExcepcion() {
        assertThrows(PagoRechazadoException.class, () -> tarjetas.cobrarTarjetaPublica("fase0-codigo",
                "4000000000000002","JUAN PEREZ","12/39","123"));
        assertEquals(1L, contar("pago")); assertEquals("RECHAZADO", estado("pago"));
        assertEquals(0L, contar("ingreso")); assertEquals("EMITIDO", estado("comprobante"));
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='PAGO_TARJETA_RECHAZADO'",Long.class) > 0);
    }

    private Pago cobrar() { return cobros.registrarPagoInterno(CONT,100,700,800,new BigDecimal("118"),"TRANSFERENCIA_SIMULADA","F0-OP"); }
    private long contar(String tabla) { return jdbc.queryForObject("SELECT COUNT(*) FROM "+tabla,Long.class); }
    private String estado(String tabla) { return jdbc.queryForObject("SELECT estado FROM "+tabla,String.class); }
    private Throwable raiz(Throwable error) {
        while (error.getCause() != null) error = error.getCause();
        return error;
    }
}
