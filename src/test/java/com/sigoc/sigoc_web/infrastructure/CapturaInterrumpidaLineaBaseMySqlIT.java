package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.IngresoPort;

import com.sigoc.sigoc_web.SigocWebApplication;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoExternoUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * P14: fallos inyectados verifican reserva durable y recuperación sin otra captura.
 * Un segundo contexto, sin mocks, reabre la misma BD con validate, no create-drop.
 * La pasarela es sintetica: no se realizan cargos ni llamadas a PayPal.
 */
@SpringBootTest
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CapturaInterrumpidaLineaBaseMySqlIT {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase0_caida");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r) {
        MySqlPropiedadesPrueba.registrar(r, MYSQL);
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired ProcesarPagoExternoUseCase externo;
    @MockitoBean PasarelaPagoExternaPort pasarela;
    @MockitoSpyBean IngresoPort ingresos;

    @BeforeEach void datos() {
        MySqlLineaBaseDatos.reiniciar(jdbc,clock);
        MySqlLineaBaseDatos.comprobante(jdbc,clock);
        when(pasarela.nombreProveedor()).thenReturn("PAYPAL_SANDBOX");
    }

    @Test void interrupcionTrasReservaSobreviveAlReinicioYElReplayNoReintentaCaptura() {
        when(pasarela.capturarOrden("orden-f0")).thenAnswer(i -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals("PENDIENTE_CAPTURA",estado());
            throw new InterrupcionSimulada();
        });
        assertThrows(InterrupcionSimulada.class, () -> externo.capturarPublico("fase0-codigo","orden-f0"));
        comprobarReservaSinConsolidar();
        comprobarReinicio();
        verify(pasarela,times(1)).capturarOrden("orden-f0");
    }

    @Test void aprobacionExternaSeguidaDeFalloLocalDejaReservaSinPagoTrasReinicio() {
        AtomicInteger aprobacionesSimuladas = new AtomicInteger();
        when(pasarela.capturarOrden("orden-f0")).thenAnswer(i -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            aprobacionesSimuladas.incrementAndGet();
            return new PasarelaPagoExternaPort.ResultadoCaptura(true,"captura-f0",new BigDecimal("31.47"),"USD","COMPLETED");
        });
        doAnswer(i -> { i.callRealMethod(); throw new InterrupcionSimulada(); }).when(ingresos).guardar(any());
        assertThrows(InterrupcionSimulada.class, () -> externo.capturarPublico("fase0-codigo","orden-f0"));
        assertEquals(1,aprobacionesSimuladas.get());
        comprobarReservaSinConsolidar();
        comprobarReinicioConfirmado();
        assertEquals(1,aprobacionesSimuladas.get(),"El harness no debe recapturar para consultar el resultado");
    }

    @Test void runtimeExceptionTecnicaConservaReservaYExigeRevisionSinReabrir() {
        when(pasarela.capturarOrden("orden-f0")).thenThrow(new IllegalStateException("conexion-f0"));
        var error = assertThrows(ReglaNegocioException.class, () -> externo.capturarPublico("fase0-codigo","orden-f0"));
        assertTrue(error.getMessage().contains("revision"));
        assertEquals("PENDIENTE_CAPTURA",estado());
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM pago",Long.class));
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM ingreso",Long.class));
    }

    private void comprobarReservaSinConsolidar() {
        assertEquals("PENDIENTE_CAPTURA",estado());
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM pago",Long.class));
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM ingreso",Long.class));
        assertEquals("FACTURADA",jdbc.queryForObject("SELECT estado FROM valorizacion WHERE id_valorizacion=700",String.class));
    }

    private void comprobarReinicioConfirmado() { comprobarReinicio(true); }
    private void comprobarReinicio() { comprobarReinicio(false); }
    private void comprobarReinicio(boolean confirmado) {
        try (var reinicio = new SpringApplicationBuilder(SigocWebApplication.class).web(WebApplicationType.NONE).run(
                "--spring.flyway.url="+MYSQL.getJdbcUrl(), "--spring.flyway.user="+MYSQL.getUsername(), "--spring.flyway.password="+MYSQL.getPassword(),
                "--spring.datasource.url="+MYSQL.getJdbcUrl(), "--spring.datasource.username="+MYSQL.getUsername(),
                "--spring.datasource.password="+MYSQL.getPassword(), "--spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
                "--spring.jpa.database-platform=org.hibernate.dialect.MySQLDialect", "--spring.jpa.hibernate.ddl-auto=validate",
                "--spring.main.banner-mode=off", "--sigoc.paypal.client-id=", "--sigoc.paypal.client-secret=")) {
            JdbcTemplate nuevaConexion = reinicio.getBean(JdbcTemplate.class);
            assertEquals("PENDIENTE_CAPTURA",nuevaConexion.queryForObject("SELECT estado FROM comprobante WHERE id_comprobante=800",String.class));
            if(confirmado){
                var pago=reinicio.getBean(ProcesarPagoExternoUseCase.class).capturarPublico("fase0-codigo","orden-f0");
                assertNotNull(pago.getIdPago());
                assertEquals(1L,nuevaConexion.queryForObject("SELECT COUNT(*) FROM ingreso",Long.class));
            } else {
                var error=assertThrows(ReglaNegocioException.class,()->reinicio.getBean(ProcesarPagoExternoUseCase.class).capturarPublico("fase0-codigo","orden-f0"));
                assertTrue(error.getMessage().contains("proceso de cobro"),error.getMessage());
                assertEquals(0L,nuevaConexion.queryForObject("SELECT COUNT(*) FROM pago",Long.class));
            }
        }
        // El contexto original no se cerro: se simula perdida del orquestador con nuevo contexto/pool.
        // Las caídas de proceso OS se prueban por separado en CapturaDurableMySqlIT.
        if(!confirmado)comprobarReservaSinConsolidar();
    }

    private String estado() { return jdbc.queryForObject("SELECT estado FROM comprobante WHERE id_comprobante=800",String.class); }
    private static final class InterrupcionSimulada extends Error {}
    @Test void capturaAprobadaConsolidaUnIngresoYElReplayNoRecaptura(){
        when(pasarela.capturarOrden("orden-f1")).thenAnswer(i->{
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals("PENDIENTE_CAPTURA",estado());
            return new PasarelaPagoExternaPort.ResultadoCaptura(true,"captura-f1",new BigDecimal("31.47"),"USD","COMPLETED");
        });
        var pago=externo.capturarPublico("fase0-codigo","orden-f1");
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM pago",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM ingreso",Integer.class));
        assertEquals(pago.getIdPago(),jdbc.queryForObject("SELECT id_pago FROM ingreso",Integer.class));
        assertEquals(pago.getIdIngresoGenerado(),jdbc.queryForObject("SELECT id_ingreso FROM ingreso",Integer.class));
        assertEquals("PAGADO",estado());
        assertEquals(pago.getIdPago(),externo.capturarPublico("fase0-codigo","orden-f1").getIdPago());
        verify(pasarela,times(1)).capturarOrden("orden-f1");
    }
}
