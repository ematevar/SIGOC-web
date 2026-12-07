package com.sigoc.sigoc_web.infrastructure.adapters;

import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import com.sigoc.sigoc_web.support.notificaciones.infrastructure.NotificacionesHttpAdapter;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NotificacionesHttpAdapterTest {

    private HttpServer servidor;
    private final List<String> pedidos = new ArrayList<>();
    private volatile int estado = 200;
    private volatile String respuesta = "{}";

    @BeforeEach
    void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", intercambio -> {
            pedidos.add(intercambio.getRequestMethod() + " " + intercambio.getRequestURI().getPath()
                    + " " + intercambio.getRequestHeaders().getFirst("X-Api-Key")
                    + " " + new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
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

    private NotificacionesHttpAdapter adaptador() {
        return new NotificacionesHttpAdapter("http://127.0.0.1:" + servidor.getAddress().getPort(), "interna");
    }

    @Test
    void usaElContratoV1ConLaClaveInterna() {
        respuesta = "{\"encolados\":1}";
        assertEquals(1, adaptador().enviar(List.of("usuario:7"), "stock:1", "hola"));
        assertTrue(pedidos.getFirst().startsWith("POST /api/v1/mensajes interna "), pedidos.getFirst());
        assertTrue(pedidos.getFirst().contains("\"destinatarios\":[\"usuario:7\"]"), pedidos.getFirst());

        respuesta = "{\"url\":\"https://t.me/sigoc_bot?start=x\",\"expiraEn\":\"2026-12-05T15:10:00Z\"}";
        assertEquals("https://t.me/sigoc_bot?start=x", adaptador().crearEnlace("usuario:7").url());
        assertTrue(pedidos.get(1).startsWith("PUT /api/v1/vinculos/usuario:7 interna"), pedidos.get(1));
    }

    @Test
    void rechazaEnlacesAjenosYOcultaElErrorDelServicio() {
        respuesta = "{\"url\":\"https://otro.example/x\"}";
        assertThrows(ServicioNoDisponibleException.class, () -> adaptador().crearEnlace("usuario:7"));
        estado = 500;
        respuesta = "{\"detalle\":\"interno\"}";
        var error = assertThrows(ServicioNoDisponibleException.class, () -> adaptador().vinculado("usuario:7"));
        assertFalse(error.getMessage().contains("interno"));
    }

    @Test
    void sinConfiguracionQuedaDeshabilitadoYNoAdmiteHttpExterno() {
        var apagado = new NotificacionesHttpAdapter("", "");
        assertFalse(apagado.disponible());
        assertThrows(ServicioNoDisponibleException.class, () -> apagado.vinculado("usuario:1"));
        assertThrows(IllegalArgumentException.class,
                () -> new NotificacionesHttpAdapter("http://avisos.example.com", "interna"));
    }
}
