package com.sigoc.notificaciones;

import com.sigoc.notificaciones.application.port.MensajeriaPort;
import com.sigoc.notificaciones.application.port.BandejaTelegramPort;
import com.sigoc.notificaciones.infrastructure.persistence.RepositorioJdbc;
import com.sigoc.notificaciones.application.service.ProcesarTelegramService;
import com.sigoc.notificaciones.application.service.EnvioService;
import com.sigoc.notificaciones.application.service.VinculoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Clock;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Base H2 real en memoria y Telegram simulado: no sale a internet. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:notificaciones;DB_CLOSE_DELAY=-1",
        "notificaciones.clave-interna=clave-de-prueba",
        "notificaciones.telegram.activo=false"})
@AutoConfigureMockMvc
class NotificacionesServicioTest {

    @Autowired MockMvc mvc;
    @Autowired VinculoService vinculos;
    @Autowired EnvioService envios;
    @Autowired JdbcTemplate jdbc;
    @Autowired BandejaTelegramPort bandeja;
    @Autowired ProcesarTelegramService procesador;
    @MockitoSpyBean RepositorioJdbc repositorio;
    @MockitoBean MensajeriaPort mensajeria;
    private long siguiente;

    @BeforeEach
    void limpiar() {
        jdbc.update("DELETE FROM envio");
        jdbc.update("DELETE FROM vinculo");
        jdbc.update("DELETE FROM telegram_entrada");
        jdbc.update("UPDATE telegram_cursor SET siguiente=0");
        siguiente = 0;
        when(mensajeria.configurada()).thenReturn(true);
        when(mensajeria.nombreBot()).thenReturn("sigoc_bot");
        when(mensajeria.enviar(anyLong(), anyString())).thenReturn(MensajeriaPort.Resultado.ENVIADO);
    }

    private String enlace(String sujeto) {
        String url = vinculos.crearEnlace(sujeto).url();
        assertTrue(url.startsWith("https://t.me/sigoc_bot?start="), url);
        return url.substring(url.indexOf('=') + 1);
    }

    private void recibir(long chat, boolean privado, String texto) {
        bandeja.guardar(List.of(VinculoService.preparar(
                new MensajeriaPort.Actualizacion(siguiente++, chat, privado, texto))));
        procesador.procesarSiguiente();
    }

    @Test
    void elEnlaceEsDeUnSoloUsoYNoSeGuardaEnClaro() {
        String codigo = enlace("usuario:7");
        assertNotEquals(codigo, jdbc.queryForObject("SELECT token_hash FROM vinculo", String.class));

        recibir(100, false, "/start " + codigo);
        assertFalse(vinculos.vinculado("usuario:7"), "un grupo no puede vincularse");
        recibir(100, true, "/start " + codigo);
        assertTrue(vinculos.vinculado("usuario:7"));
        recibir(200, true, "/start " + codigo);
        assertEquals(100L, jdbc.queryForObject("SELECT chat_id FROM vinculo", Long.class));

        recibir(100, true, "/stop");
        assertFalse(vinculos.vinculado("usuario:7"));
    }

    @Test
    void unEnlaceVencidoNoVincula() {
        String codigo = enlace("usuario:8");
        jdbc.update("UPDATE vinculo SET token_expira = TIMESTAMP '2000-01-01 00:00:00'");
        recibir(100, true, "/start " + codigo);
        assertFalse(vinculos.vinculado("usuario:8"));
    }

    @Test
    void noRepiteUnAvisoYOmiteAQuienNoEstaVinculado() {
        recibir(100, true, "/start " + enlace("usuario:1"));
        clearInvocations(mensajeria);

        assertEquals(1, envios.encolar(List.of("usuario:1", "usuario:2"), "stock:1", "hola"));
        assertEquals(0, envios.encolar(List.of("usuario:1"), "stock:1", "hola"));
        envios.despachar();
        envios.despachar();

        verify(mensajeria, times(1)).enviar(100, "hola");
        assertEquals("ENVIADO", jdbc.queryForObject("SELECT estado FROM envio", String.class));
    }

    @Test
    void reintentaMasTardeYDesvinculaSiElUsuarioBloqueoElBot() {
        recibir(100, true, "/start " + enlace("usuario:1"));
        when(mensajeria.enviar(anyLong(), eq("a"))).thenReturn(MensajeriaPort.Resultado.reintentar(Duration.ZERO));
        envios.encolar(List.of("usuario:1"), "a", "a");
        envios.despachar();
        envios.despachar();
        assertEquals(1, jdbc.queryForObject("SELECT intentos FROM envio WHERE clave='a'", Integer.class));
        assertEquals("PENDIENTE", jdbc.queryForObject("SELECT estado FROM envio WHERE clave='a'", String.class));

        when(mensajeria.enviar(anyLong(), eq("b"))).thenReturn(MensajeriaPort.Resultado.BLOQUEADO);
        envios.encolar(List.of("usuario:1"), "b", "b");
        envios.despachar();
        assertFalse(vinculos.vinculado("usuario:1"));
    }

    @Test
    void unReinicioNoReiniciaIntentosYUnAcusePerdidoPuedeRepetirElAviso() {
        recibir(100, true, "/start " + enlace("usuario:1"));
        envios.encolar(List.of("usuario:1"), "caida", "aviso");
        doThrow(new IllegalStateException("Caída después de que Telegram aceptó"))
                .when(repositorio).marcar(anyLong(), eq("ENVIADO"), anyInt(), any());
        assertThrows(IllegalStateException.class, envios::despachar);
        assertEquals(1, jdbc.queryForObject("SELECT intentos FROM envio", Integer.class));
        var reiniciado = new EnvioService(repositorio, mensajeria, Clock.systemUTC());
        reiniciado.despachar();
        verify(mensajeria, times(1)).enviar(100, "aviso"); // La reserva impide repetir inmediatamente.

        jdbc.update("UPDATE envio SET proximo_intento=TIMESTAMP '2000-01-01 00:00:00'");
        doCallRealMethod().when(repositorio).marcar(anyLong(), eq("ENVIADO"), anyInt(), any());
        reiniciado.despachar();
        verify(mensajeria, times(2)).enviar(100, "aviso"); // La entrega no es exactamente una vez.
        assertEquals(2, jdbc.queryForObject("SELECT intentos FROM envio", Integer.class));
        assertEquals("ENVIADO", jdbc.queryForObject("SELECT estado FROM envio", String.class));
    }

    @Test
    void inclusoLasCaidasDespuesDelEnvioAgotanElLimiteDeCincoIntentos() {
        recibir(100, true, "/start " + enlace("usuario:1"));
        envios.encolar(List.of("usuario:1"), "caidas", "aviso");
        doThrow(new IllegalStateException()).when(repositorio).marcar(anyLong(), eq("ENVIADO"), anyInt(), any());
        for (int i = 0; i < 5; i++) {
            jdbc.update("UPDATE envio SET proximo_intento=TIMESTAMP '2000-01-01 00:00:00'");
            assertThrows(IllegalStateException.class, () -> new EnvioService(repositorio, mensajeria, Clock.systemUTC()).despachar());
        }
        jdbc.update("UPDATE envio SET proximo_intento=TIMESTAMP '2000-01-01 00:00:00'");
        envios.despachar();
        verify(mensajeria, times(5)).enviar(100, "aviso");
        assertEquals("FALLIDO", jdbc.queryForObject("SELECT estado FROM envio", String.class));
        assertEquals(5, jdbc.queryForObject("SELECT intentos FROM envio", Integer.class));
    }

    @Test
    void todoExigeClaveYLaEntradaSeValida() throws Exception {
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/metrics/sigoc.notificaciones.envios")
                        .header("X-Api-Key", "clave-de-prueba").param("tag", "estado:FALLIDO"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.measurements[0].value").value(0));
        mvc.perform(get("/api/v1/vinculos/usuario:1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/vinculos/usuario:1").header("X-Api-Key", "otra")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/vinculos/usuario:1").header("X-Api-Key", "clave-de-prueba"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.vinculado").value(false));
        mvc.perform(get("/api/v1/vinculos/admin").header("X-Api-Key", "clave-de-prueba"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/mensajes").header("X-Api-Key", "clave-de-prueba")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"destinatarios\":[\"usuario:1\"],\"clave\":\"con espacios\",\"texto\":\"x\"}"))
                .andExpect(status().isBadRequest());
    }
}
