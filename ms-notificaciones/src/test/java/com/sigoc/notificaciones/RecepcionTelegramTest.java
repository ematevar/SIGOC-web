package com.sigoc.notificaciones;

import com.sigoc.notificaciones.application.port.BandejaTelegramPort;
import com.sigoc.notificaciones.application.port.MensajeriaPort;
import com.sigoc.notificaciones.application.service.ProcesarTelegramService;
import com.sigoc.notificaciones.application.service.VinculoService;
import com.sigoc.notificaciones.infrastructure.persistence.BandejaTelegramJdbc;
import com.sigoc.notificaciones.infrastructure.telegram.TareasTelegram;
import com.sigoc.notificaciones.infrastructure.telegram.BandejaTelegramHealthIndicator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:recepcion;DB_CLOSE_DELAY=-1",
        "notificaciones.telegram.activo=false"})
class RecepcionTelegramTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired VinculoService vinculos;
    @Autowired ProcesarTelegramService procesador;
    @Autowired BandejaTelegramHealthIndicator salud;
    @MockitoSpyBean BandejaTelegramJdbc bandeja;
    @MockitoBean MensajeriaPort canal;
    private TareasTelegram tareas;

    @BeforeEach
    void preparar() {
        jdbc.update("DELETE FROM telegram_entrada");
        jdbc.update("UPDATE telegram_cursor SET siguiente=0");
        jdbc.update("DELETE FROM envio");
        jdbc.update("DELETE FROM vinculo");
        when(canal.configurada()).thenReturn(true);
        when(canal.nombreBot()).thenReturn("sigoc_bot");
        when(canal.enviar(anyLong(), anyString())).thenAnswer(invocacion -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive(), "HTTP fuera de la transacción");
            return MensajeriaPort.Resultado.ENVIADO;
        });
        tareas = nuevasTareas();
    }

    private TareasTelegram nuevasTareas() {
        return new TareasTelegram(canal, bandeja, procesador, null, Clock.systemUTC(), true);
    }

    private void recibir(long id, String texto) {
        when(canal.recibir(anyLong())).thenReturn(List.of(new MensajeriaPort.Actualizacion(id, 100, true, texto)));
        tareas.recibir();
    }

    private String token() {
        String url = vinculos.crearEnlace("usuario:7").url();
        return url.substring(url.indexOf('=') + 1);
    }

    @Test
    void guardaAntesDeConfirmarYRecuperaElCursorTrasRecrearElReceptor() {
        String token = token();
        recibir(42, "/start " + token);
        assertEquals(43, bandeja.siguiente());
        assertFalse(vinculos.vinculado("usuario:7"), "La recepción no modifica aún el vínculo");
        String hash = jdbc.queryForObject("SELECT token_hash FROM telegram_entrada WHERE id=42", String.class);
        assertEquals(64, hash.length());
        assertFalse(hash.contains(token));

        clearInvocations(canal);
        nuevasTareas().recibir();
        verify(canal).recibir(43);
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM telegram_entrada", Integer.class));
        nuevasTareas().procesar();
        assertTrue(vinculos.vinculado("usuario:7"));
        assertEquals("PROCESADO", jdbc.queryForObject("SELECT estado FROM telegram_entrada", String.class));
        assertNull(jdbc.queryForObject("SELECT token_hash FROM telegram_entrada", String.class));
    }

    @Test
    void revierteVinculoYMarcadoJuntosYReintentaSinPerderElToken() {
        recibir(42, "/start " + token());
        doThrow(new IllegalStateException("No registrar este texto privado")).when(bandeja).completar(42);
        tareas.procesar();
        assertFalse(vinculos.vinculado("usuario:7"));
        assertNotNull(jdbc.queryForObject("SELECT token_hash FROM vinculo", String.class));
        assertEquals("PENDIENTE", jdbc.queryForObject("SELECT estado FROM telegram_entrada", String.class));
        assertEquals(1, jdbc.queryForObject("SELECT intentos FROM telegram_entrada", Integer.class));
        assertEquals("IllegalStateException", jdbc.queryForObject("SELECT ultimo_error FROM telegram_entrada", String.class));
        verify(canal, never()).enviar(anyLong(), anyString());

        doCallRealMethod().when(bandeja).completar(42);
        jdbc.update("UPDATE telegram_entrada SET proximo_intento=TIMESTAMP '2000-01-01 00:00:00'");
        nuevasTareas().procesar();
        assertTrue(vinculos.vinculado("usuario:7"));
        tareas.procesar();
        verify(canal, times(1)).enviar(eq(100L), contains("vinculada"));
    }

    @Test
    void unStopFallidoNoSePierdeNiPermiteAdelantarOtrosComandos() {
        recibir(40, "/start " + token());
        tareas.procesar();
        recibir(41, "/stop");
        recibir(42, "/help");
        doThrow(new IllegalStateException()).when(bandeja).completar(41);
        for (int i = 0; i < 5; i++) {
            jdbc.update("UPDATE telegram_entrada SET proximo_intento=TIMESTAMP '2000-01-01 00:00:00'");
            tareas.procesar();
        }
        assertTrue(vinculos.vinculado("usuario:7"), "El rollback incluye /stop");
        assertEquals("FALLIDO", jdbc.queryForObject("SELECT estado FROM telegram_entrada WHERE id=41", String.class));
        assertEquals("DOWN", salud.health().getStatus().getCode());
        assertEquals("PENDIENTE", jdbc.queryForObject("SELECT estado FROM telegram_entrada WHERE id=42", String.class));
        nuevasTareas().procesar();
        assertEquals(5, jdbc.queryForObject("SELECT intentos FROM telegram_entrada WHERE id=41", Integer.class));

        doCallRealMethod().when(bandeja).completar(41);
        jdbc.update("UPDATE telegram_entrada SET estado='PENDIENTE',intentos=0," +
                "proximo_intento=TIMESTAMP '2000-01-01 00:00:00' WHERE id=41");
        nuevasTareas().procesar();
        assertFalse(vinculos.vinculado("usuario:7"));
        assertEquals("UP", salud.health().getStatus().getCode());
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM telegram_entrada WHERE estado='PROCESADO'", Integer.class));
    }

    @Test
    void falloDelLoteNoAvanzaCursorYSeRecuperaConReentrega() {
        when(canal.recibir(anyLong())).thenReturn(List.of(
                new MensajeriaPort.Actualizacion(42, 100, true, "/stop"),
                new MensajeriaPort.Actualizacion(42, 100, true, "/stop")));
        tareas.recibir();
        assertEquals(0, bandeja.siguiente());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM telegram_entrada", Integer.class));
        recibir(42, "/stop");
        assertEquals(43, bandeja.siguiente());
    }

    @Test
    void falloDelAcuseNoRevierteNiRepiteLaOperacionConfirmada() {
        recibir(42, "/start " + token());
        when(canal.enviar(anyLong(), anyString())).thenThrow(new IllegalStateException());
        tareas.procesar();
        assertTrue(vinculos.vinculado("usuario:7"));
        nuevasTareas().procesar();
        verify(canal, times(1)).enviar(anyLong(), anyString());
    }

    @Test
    void ignoraGruposSinPersistirTextoNiToken() {
        var mensaje = VinculoService.preparar(new MensajeriaPort.Actualizacion(1, 100, false, "/start secreto"));
        assertEquals(BandejaTelegramPort.Comando.IGNORAR, mensaje.comando());
        assertNull(mensaje.tokenHash());
        bandeja.guardar(List.of(mensaje));
        tareas.procesar();
        verify(canal, never()).enviar(anyLong(), anyString());
    }

    @Test
    void respetaLaEsperaEntreReintentos() {
        recibir(42, "/stop");
        doThrow(new IllegalStateException()).when(bandeja).completar(42);
        tareas.procesar();
        tareas.procesar();
        assertEquals(1, jdbc.queryForObject("SELECT intentos FROM telegram_entrada", Integer.class));
        verify(bandeja, times(1)).completar(42);
    }
}
