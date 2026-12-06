package com.sigoc.sigoc_web.infrastructure.adapters;

import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort.*;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.ModelosHttpAdapter;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.OpenMeteoAdapter;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ResilienciaReportesHttpTest {
    private HttpServer servidor;
    private final ExecutorService ejecutor = Executors.newVirtualThreadPerTaskExecutor();
    private final AtomicInteger peticiones = new AtomicInteger();
    private final CountDownLatch entro = new CountDownLatch(1);
    private final CountDownLatch liberar = new CountDownLatch(1);
    private volatile int estado = 200;
    private volatile boolean gotear;
    private volatile boolean bloquear;
    private volatile String forecast = "{\"daily\":{\"precipitation_sum\":[0,0,0,0,0,0,0]}}";
    private volatile String modelos = "{\"resultados\":[{\"id\":\"1\",\"probabilidad\":0.5}]}";
    private final Reloj reloj = new Reloj();

    @BeforeEach
    void iniciar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.setExecutor(ejecutor);
        servidor.createContext("/", x -> {
            peticiones.incrementAndGet();
            x.getRequestBody().readAllBytes();
            String ruta = x.getRequestURI().getPath();
            String cuerpo = ruta.endsWith("/search")
                    ? "{\"results\":[{\"name\":\"Lima\",\"latitude\":-12.0,\"longitude\":-77.0}]}"
                    : ruta.endsWith("/forecast") ? forecast : modelos;
            try {
                if (bloquear) { entro.countDown(); liberar.await(5, TimeUnit.SECONDS); }
                byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
                x.getResponseHeaders().add("Content-Type", "application/json");
                x.sendResponseHeaders(estado, bytes.length);
                if (gotear && !ruta.endsWith("/search")) {
                    for (byte b : bytes) {
                        x.getResponseBody().write(b);
                        x.getResponseBody().flush();
                        Thread.sleep(30);
                    }
                } else x.getResponseBody().write(bytes);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally { x.close(); }
        });
        servidor.start();
    }

    @AfterEach
    void detener() throws Exception {
        liberar.countDown();
        servidor.stop(0);
        ejecutor.shutdownNow();
        assertTrue(ejecutor.awaitTermination(3, TimeUnit.SECONDS));
    }

    private String base() { return "http://127.0.0.1:" + servidor.getAddress().getPort(); }

    @Test
    void pausaTodoElProveedorYRecuperaLaConsultaSinReiniciar() {
        var clima = new OpenMeteoAdapter(true, base(), base(), reloj);
        try {
            estado = 503;
            assertTrue(clima.lluviaProximaSemana("Lima").isEmpty());
            assertTrue(clima.lluviaProximaSemana("Lima").isEmpty());
            assertTrue(clima.lluviaProximaSemana("Arequipa").isEmpty());
            assertEquals(1, peticiones.get());
            estado = 200;
            reloj.ahora = reloj.ahora.plusSeconds(31);
            assertEquals(0, clima.lluviaProximaSemana("Lima").orElseThrow().diasConLluvia());
            assertEquals(3, peticiones.get());
        } finally { clima.cerrar(); }
    }

    @Test
    void unaConsultaEnCursoNoDisparaMasConsultasNiBloqueaOtrosUsuarios() throws Exception {
        var clima = new OpenMeteoAdapter(true, base(), base(), reloj);
        try {
            bloquear = true;
            estado = 503;
            Future<?> primera = ejecutor.submit(() -> clima.lluviaProximaSemana("Lima"));
            assertTrue(entro.await(3, TimeUnit.SECONDS));
            for (int i = 0; i < 20; i++) assertTrue(clima.lluviaProximaSemana("Arequipa").isEmpty());
            assertEquals(1, peticiones.get());
            liberar.countDown();
            primera.get(3, TimeUnit.SECONDS);
        } finally { clima.cerrar(); }
    }

    @Test
    void elPlazoIncluyeUnCuerpoQueLlegaLentamente() {
        gotear = true;
        var clima = new OpenMeteoAdapter(true, base(), base(), reloj);
        var modelo = new ModelosHttpAdapter(base(), "prueba");
        try {
            assertTimeout(Duration.ofSeconds(3), () -> {
                assertTrue(clima.lluviaProximaSemana("Lima", Duration.ofMillis(200)).isEmpty());
                assertThrows(ServicioNoDisponibleException.class, () -> modelo.riesgoAtraso(
                        List.of(new FactoresObra("1", 0.5, 0.2, 0.8, 0)), Duration.ofMillis(200)));
            });
        } finally { clima.cerrar(); modelo.cerrar(); }
    }

    @Test
    void unPronosticoIncompletoNoEquivaleACeroLluvia() {
        var clima = new OpenMeteoAdapter(true, base(), base(), reloj);
        try {
            forecast = "{\"daily\":{\"precipitation_sum\":[0,0,null,0,0,0,0]}}";
            assertTrue(clima.lluviaProximaSemana("Lima").isEmpty());
            assertTrue(clima.lluviaProximaSemana("Arequipa").isEmpty());
            assertEquals(2, peticiones.get());
        } finally { clima.cerrar(); }
    }

    @Test
    void respuestasIncompletasDeModelosProducenErrorControlado() {
        var modelo = new ModelosHttpAdapter(base(), "prueba");
        try {
            modelos = "{\"resultados\":[{\"id\":\"1\",\"pendiente\":0,\"pronostico\":[10]}]}";
            assertThrows(ServicioNoDisponibleException.class,
                    () -> modelo.tendencias(List.of(new Muestra("1", new double[]{1,2,3})), 3));
            modelos = "{\"suficiente\":true,\"resultados\":[]}";
            assertThrows(ServicioNoDisponibleException.class,
                    () -> modelo.anomalias(List.of(new Muestra("1", new double[]{1}))));
            modelos = "{\"suficiente\":true,\"resultados\":[{\"id\":\"1\",\"puntaje\":0.9}]}";
            assertThrows(ServicioNoDisponibleException.class,
                    () -> modelo.anomalias(List.of(new Muestra("1", new double[]{1}))));
        } finally { modelo.cerrar(); }
    }

    private static class Reloj extends Clock {
        private Instant ahora = Instant.parse("2026-12-06T12:00:00Z");
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return this; }
        public Instant instant() { return ahora; }
    }
}
