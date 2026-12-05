package com.sigoc.notificaciones;

import com.sigoc.notificaciones.application.port.MensajeriaPort;
import com.sigoc.notificaciones.infrastructure.telegram.TelegramAdapter;
import com.sigoc.notificaciones.infrastructure.telegram.TelegramNoDisponibleException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(OutputCaptureExtension.class)
class TelegramAdapterTest {

    private static final String MARCA = "marca-ficticia";
    private HttpServer servidor;
    private volatile int estado = 200;
    private volatile String cuerpo = "{\"ok\":true,\"result\":{\"username\":\"sigoc_bot\"}}";
    private volatile String pedido;

    @BeforeEach
    void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", intercambio -> {
            pedido = new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado, bytes.length);
            intercambio.getResponseBody().write(bytes);
            intercambio.close();
        });
        servidor.start();
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    private TelegramAdapter adaptador() {
        return new TelegramAdapter(MARCA, "http://127.0.0.1:" + servidor.getAddress().getPort(), 0);
    }

    @Test
    void interpretaElBotYLosMensajes() {
        assertEquals("sigoc_bot", adaptador().nombreBot());
        cuerpo = "{\"ok\":true,\"result\":[{\"update_id\":5,\"message\":{\"chat\":{\"id\":9,\"type\":\"private\"},\"text\":\"/stop\"}}]}";
        assertEquals(new MensajeriaPort.Actualizacion(5, 9, true, "/stop"), adaptador().recibir(0).getFirst());
        adaptador().enviar(9, "<b>texto</b>");
        assertFalse(pedido.contains("parse_mode"), pedido);
    }

    @Test
    void ningunFalloEscribeElTokenEnLosRegistros(CapturedOutput salida) {
        TelegramAdapter adaptador = adaptador();
        estado = 401;
        var error = assertThrows(TelegramNoDisponibleException.class, adaptador::nombreBot);
        assertNull(error.getCause());
        assertEquals(MensajeriaPort.Estado.REINTENTAR, adaptador.enviar(1, "x").estado());
        estado = 403;
        assertEquals(MensajeriaPort.Estado.BLOQUEADO, adaptador.enviar(1, "x").estado());
        servidor.stop(0);
        adaptador.enviar(1, "x");
        assertThrows(TelegramNoDisponibleException.class, () -> adaptador.recibir(0));
        assertFalse(salida.getAll().contains(MARCA), salida.getAll());
    }

    @Test
    void sinTokenQuedaDeshabilitado() {
        var sinToken = new TelegramAdapter("", "http://127.0.0.1:1", 0);
        assertFalse(sinToken.configurada());
        assertThrows(TelegramNoDisponibleException.class, sinToken::nombreBot);
    }
}
