package com.sigoc.sigoc_web.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.adapters.LectorFacturaHttpAdapter;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Verifica el contrato v1 contra un servidor local; no sale a internet ni usa llaves reales. */
class LectorFacturaHttpAdapterTest {

    private static final String RESPUESTA = """
            {"rucEmisor":"20131312955","razonSocialEmisor":"Los Andes","tipoComprobante":"FACTURA",
             "serieNumero":"F001-1","fechaEmision":"2026-11-28","moneda":"PEN",
             "items":[{"descripcion":"Cemento","unidad":"bls","cantidad":2,"precioUnitario":26.5,"importe":53}],
             "subtotal":53,"igv":9.54,"total":62.54,"advertencias":["revisa"],"verificacionQr":"COINCIDE",
             "requiereRevision":true}
            """;

    private HttpServer servidor;
    private volatile int estado = 200;
    private final AtomicReference<String> claveRecibida = new AtomicReference<>();
    private final AtomicReference<String> cuerpoRecibido = new AtomicReference<>();

    @BeforeEach
    void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/api/v1/facturas/lecturas", intercambio -> {
            claveRecibida.set(intercambio.getRequestHeaders().getFirst("X-Api-Key"));
            cuerpoRecibido.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
            byte[] cuerpo = (estado == 200 ? RESPUESTA : "{\"mensaje\":\"detalle interno\"}")
                    .getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado, cuerpo.length);
            intercambio.getResponseBody().write(cuerpo);
            intercambio.close();
        });
        servidor.start();
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    private LectorFacturaHttpAdapter adaptador() {
        return new LectorFacturaHttpAdapter(
                "http://127.0.0.1:" + servidor.getAddress().getPort(), "clave-de-prueba", 5);
    }

    @Test
    void enviaClaveYArchivoEInterpretaElContrato() {
        var lectura = adaptador().leer(new byte[]{1, 2, 3}, "image/jpeg");

        assertEquals("clave-de-prueba", claveRecibida.get());
        assertTrue(cuerpoRecibido.get().contains("name=\"archivo\""), cuerpoRecibido.get());
        assertTrue(cuerpoRecibido.get().contains("comprobante.jpeg"));
        assertEquals("20131312955", lectura.rucEmisor());
        assertEquals(LocalDate.of(2026, 11, 28), lectura.fechaEmision());
        assertEquals(new BigDecimal("26.5"), lectura.items().getFirst().precioUnitario());
        assertEquals("COINCIDE", lectura.verificacionQr());
    }

    @Test
    void traduceErroresSinReenviarDetallesInternos() {
        for (int codigo : new int[]{400, 413, 422}) {
            estado = codigo;
            var error = assertThrows(ReglaNegocioException.class, () -> adaptador().leer(new byte[]{1}, "image/png"));
            assertFalse(error.getMessage().contains("interno"));
        }
        for (int codigo : new int[]{401, 500, 503}) {
            estado = codigo;
            assertThrows(ServicioNoDisponibleException.class, () -> adaptador().leer(new byte[]{1}, "image/png"));
        }
    }

    @Test
    void sinConfiguracionQuedaDeshabilitado() {
        for (var lector : new LectorFacturaHttpAdapter[]{
                new LectorFacturaHttpAdapter("", "clave", 5),
                new LectorFacturaHttpAdapter("http://localhost:8085", "", 5)}) {
            assertThrows(ServicioNoDisponibleException.class, () -> lector.leer(new byte[]{1}, "image/png"));
        }
    }

    @Test
    void laClaveSoloViajaSinTlsDentroDeLaRedLocal() {
        assertDoesNotThrow(() -> new LectorFacturaHttpAdapter("http://ms-inteligencia:8085", "c", 5));
        assertDoesNotThrow(() -> new LectorFacturaHttpAdapter("https://ia.ejemplo.pe", "c", 5));
        for (String url : new String[]{"http://ia.ejemplo.pe", "http://10.0.0.5:8085",
                "https://usuario@ia.ejemplo.pe", "ftp://localhost"}) {
            assertThrows(IllegalArgumentException.class, () -> new LectorFacturaHttpAdapter(url, "c", 5), url);
        }
    }
}
