package com.sigoc.sigoc_web.infrastructure.adapters;

import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort.Muestra;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort.FactoresObra;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.ModelosHttpAdapter;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.OpenMeteoAdapter;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ReportesInteligentesHttpTest {

    private HttpServer servidor;
    private final List<String> pedidos = new ArrayList<>();
    private volatile int estado = 200;
    private volatile String respuesta = "{}";

    @BeforeEach
    void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", intercambio -> {
            String uri = intercambio.getRequestURI().toString();
            pedidos.add(uri + " " + intercambio.getRequestHeaders().getFirst("X-Api-Key"));
            intercambio.getRequestBody().readAllBytes();
            String cuerpo = uri.startsWith("/v1/search") ? "{\"results\":[{\"name\":\"Arequipa\",\"latitude\":-16.4,\"longitude\":-71.5}]}"
                    : uri.startsWith("/v1/forecast") ? "{\"daily\":{\"precipitation_sum\":[0.0,0.5,1.0,12.3,0,0,2]}}"
                    : respuesta;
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

    private String base() {
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    @Test
    void climaEnviaSoloLaCiudadCuentaDiasDeLluviaYUsaCache() {
        var clima = new OpenMeteoAdapter(true, base(), base(), Clock.systemUTC());

        var pronostico = clima.lluviaProximaSemana("Av. Ejército 123, Arequipa, Perú").orElseThrow();
        clima.lluviaProximaSemana("Jr. Otro 4, Arequipa");

        assertEquals(3, pronostico.diasConLluvia());
        assertEquals(2, pedidos.size(), pedidos.toString());
        assertTrue(pedidos.getFirst().startsWith("/v1/search?name=Arequipa&"), pedidos.getFirst());
        assertFalse(pedidos.toString().contains("123"));
        // Una plantilla ya codificada llegaría como %252F y la API real responde 400.
        assertTrue(pedidos.get(1).contains("timezone=America/Lima"), pedidos.get(1));
    }

    @Test
    void climaCaidoOApagadoNoRompeElReporte() {
        assertTrue(new OpenMeteoAdapter(false, base(), base(), Clock.systemUTC())
                .lluviaProximaSemana("Arequipa").isEmpty());
        assertTrue(pedidos.isEmpty());
        estado = 500;
        assertTrue(new OpenMeteoAdapter(true, base(), base(), Clock.systemUTC())
                .lluviaProximaSemana("Arequipa").isEmpty());
    }

    @Test
    void riesgoParcialNoInventaIdsNiProbabilidades() {
        var modelos = new ModelosHttpAdapter(base(), "interna");
        var muestras = List.of(new FactoresObra("1", 0.5, 0.2, 0.8, 0),
                new FactoresObra("2", 0.5, 0.2, 0.8, 0));
        respuesta = "{\"resultados\":[{\"id\":\"1\",\"probabilidad\":0}]}";
        assertEquals(Map.of("1", 0.0), modelos.riesgoAtraso(muestras));
        respuesta = "{\"resultados\":[]}";
        assertTrue(modelos.riesgoAtraso(muestras).isEmpty());
    }

    @Test
    void riesgoRechazaContratoInvalidoSinConvertirAusenciasEnCero() {
        var modelos = new ModelosHttpAdapter(base(), "interna");
        var muestras = List.of(new FactoresObra("1", 0.5, 0.2, 0.8, 0));
        for (String cuerpo : List.of("{}", "{\"resultados\":null}", "{\"resultados\":[null]}",
                "{\"resultados\":[{\"id\":\"1\"}]}",
                "{\"resultados\":[{\"id\":\"1\",\"probabilidad\":null}]}",
                "{\"resultados\":[{\"id\":\"1\",\"probabilidad\":-0.1}]}",
                "{\"resultados\":[{\"id\":\"1\",\"probabilidad\":1.1}]}",
                "{\"resultados\":[{\"id\":\"1\",\"probabilidad\":\"NaN\"}]}",
                "{\"resultados\":[{\"id\":\"9\",\"probabilidad\":0.5}]}",
                "{\"resultados\":[{\"id\":\"1\",\"probabilidad\":0.1},{\"id\":\"1\",\"probabilidad\":0.2}]}")) {
            respuesta = cuerpo;
            assertThrows(ServicioNoDisponibleException.class, () -> modelos.riesgoAtraso(muestras), cuerpo);
        }
    }

    @Test
    void modelosUsanLaClaveYOcultanErrores() {
        respuesta = "{\"suficiente\":true,\"resultados\":[{\"id\":\"1\",\"puntaje\":0.7,\"atipico\":true,\"variable\":0}]}";
        var modelos = new ModelosHttpAdapter(base(), "interna");

        assertTrue(modelos.anomalias(List.of(new Muestra("1", new double[]{1}))).resultados().getFirst().atipico());
        assertEquals("/api/v1/anomalias interna", pedidos.getFirst());

        estado = 500;
        respuesta = "{\"detalle\":\"interno\"}";
        var error = assertThrows(ServicioNoDisponibleException.class,
                () -> modelos.anomalias(List.of(new Muestra("1", new double[]{1}))));
        assertFalse(error.getMessage().contains("interno"));
        assertThrows(ServicioNoDisponibleException.class,
                () -> new ModelosHttpAdapter("", "").anomalias(List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new ModelosHttpAdapter("http://modelos.example.com", "interna"));
    }
}
