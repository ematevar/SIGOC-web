package com.sigoc.inteligencia.infrastructure.gemini;

import com.sigoc.inteligencia.domain.exception.LectorNoDisponibleException;
import com.sigoc.inteligencia.domain.exception.LecturaFallidaException;
import com.sigoc.inteligencia.domain.model.Documento;
import com.sigoc.inteligencia.domain.model.FacturaLeida;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Duration;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Simula a Gemini: no sale a internet ni gasta cuota. */
class GeminiLectorAdapterTest {

    private static final String URL = "https://gemini.prueba/v1beta/models/gemini-3.5-flash:generateContent";
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0};

    private MockRestServiceServer gemini;
    private GeminiLectorAdapter adapter;

    @BeforeEach
    void preparar() {
        RestClient.Builder builder = RestClient.builder();
        gemini = MockRestServiceServer.bindTo(builder).build();
        var props = new GeminiProperties("llave-de-prueba", "gemini-3.5-flash", "https://gemini.prueba", 10);
        adapter = new GeminiLectorAdapter(props, JsonMapper.builder().build(), builder, 0);
    }

    @Test
    void siGeminiEstaSaturadoReintentaUnaVez() {
        String ok = respuestaConTexto("{\"esComprobante\":true,\"items\":[],\"total\":10}");
        gemini.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        gemini.expect(requestTo(URL)).andRespond(withSuccess(ok, MediaType.APPLICATION_JSON));

        FacturaLeida f = adapter.leerFactura(Documento.de(JPG, 100));

        assertThat(f.total()).isEqualByComparingTo(BigDecimal.TEN);
        gemini.verify();
    }

    @Test
    void laEsperaDelReintentoNoPuedeExcederElPresupuestoTotal() {
        RestClient.Builder builder = RestClient.builder();
        var servidor = MockRestServiceServer.bindTo(builder).build();
        var limitado = new GeminiLectorAdapter(new GeminiProperties("prueba", "gemini-3.5-flash", "https://gemini.prueba", 5),
                JsonMapper.builder().build(), builder, 6000);
        servidor.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        org.junit.jupiter.api.Assertions.assertTimeout(Duration.ofSeconds(2), () ->
                assertThatThrownBy(() -> limitado.leerFactura(Documento.de(JPG, 100)))
                        .isInstanceOf(LectorNoDisponibleException.class));
        servidor.verify();
    }

    @Test
    void unaRespuestaLentaDelProveedorSeCancelaAunqueSigaEnviandoBytes() throws Exception {
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var ejecutor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor();
        servidor.setExecutor(ejecutor);
        servidor.createContext("/", x -> {
            try {
                x.getRequestBody().readAllBytes();
                byte[] cuerpo = respuestaConTexto("{\"esComprobante\":true,\"items\":[],\"total\":10}")
                        .getBytes(StandardCharsets.UTF_8);
                x.getResponseHeaders().add("Content-Type", "application/json");
                x.sendResponseHeaders(200, cuerpo.length);
                for (byte b : cuerpo) {
                    x.getResponseBody().write(b); x.getResponseBody().flush(); Thread.sleep(100);
                }
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            finally { x.close(); }
        });
        servidor.start();
        var limitado = new GeminiLectorAdapter(new GeminiProperties("prueba", "gemini-3.5-flash",
                "http://127.0.0.1:" + servidor.getAddress().getPort(), 5), JsonMapper.builder().build());
        try {
            org.junit.jupiter.api.Assertions.assertTimeout(Duration.ofSeconds(8), () ->
                    assertThatThrownBy(() -> limitado.leerFactura(Documento.de(JPG, 100)))
                            .isInstanceOf(LectorNoDisponibleException.class));
        } finally {
            limitado.cerrar(); servidor.stop(0); ejecutor.shutdownNow();
            org.junit.jupiter.api.Assertions.assertTrue(ejecutor.awaitTermination(3, java.util.concurrent.TimeUnit.SECONDS));
        }
    }

    @Test
    void siSigueSaturadoTrasElReintentoAvisaNoDisponible() {
        gemini.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        gemini.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> adapter.leerFactura(Documento.de(JPG, 100)))
                .isInstanceOf(LectorNoDisponibleException.class);
        gemini.verify();
    }

    @Test
    void modeloRetiradoPideRevisarLaConfiguracion() {
        gemini.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> adapter.leerFactura(Documento.de(JPG, 100)))
                .isInstanceOf(LectorNoDisponibleException.class)
                .hasMessageContaining("GEMINI_MODELO");
    }

    private static String respuestaConTexto(String json) {
        String escapado = json.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
        return "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"" + escapado + "\"}]},\"finishReason\":\"STOP\"}]}";
    }

    @Test
    void leeLaFacturaYNormalizaLosDatos() {
        String factura = """
                {"esComprobante":true,"rucEmisor":"20 131 312 955","razonSocialEmisor":"  Ferretería   Los Andes SAC ",
                 "tipoComprobante":"FACTURA","serieNumero":"f001 - 000245","fechaEmision":"2026-11-28","moneda":"S/",
                 "items":[{"descripcion":"Cemento Portland","unidad":"bls","cantidad":100,"precioUnitario":26.5,"importe":2650}],
                 "subtotal":2650,"igv":477,"total":3127}""";
        gemini.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "llave-de-prueba"))
                .andExpect(jsonPath("$.contents[0].parts[1].inline_data.mime_type").value("image/jpeg"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andRespond(withSuccess(respuestaConTexto(factura), MediaType.APPLICATION_JSON));

        FacturaLeida f = adapter.leerFactura(Documento.de(JPG, 100));

        assertThat(f.rucEmisor()).isEqualTo("20131312955");
        assertThat(f.razonSocialEmisor()).isEqualTo("Ferretería Los Andes SAC");
        assertThat(f.serieNumero()).isEqualTo("F001-000245");
        assertThat(f.fechaEmision()).isEqualTo(LocalDate.of(2026, 11, 28));
        assertThat(f.moneda()).isEqualTo("PEN");
        assertThat(f.items()).hasSize(1);
        assertThat(f.items().getFirst().cantidad()).isEqualByComparingTo(new BigDecimal("100"));
        assertThat(f.total()).isEqualByComparingTo(new BigDecimal("3127"));
        gemini.verify();
    }

    @Test
    void siNoEsUnComprobanteLoDice() {
        gemini.expect(requestTo(URL)).andRespond(withSuccess(
                respuestaConTexto("{\"esComprobante\":false,\"items\":[]}"), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> adapter.leerFactura(Documento.de(JPG, 100)))
                .isInstanceOf(LecturaFallidaException.class)
                .hasMessageContaining("no parece un comprobante");
    }

    @Test
    void llaveRechazadaOLimiteDeUsoSeReportanComoNoDisponible() {
        gemini.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .body("{\"error\":{\"message\":\"API key not valid\"}}").contentType(MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> adapter.leerFactura(Documento.de(JPG, 100)))
                .isInstanceOf(LectorNoDisponibleException.class)
                .hasMessageContaining("GEMINI_API_KEY");

        gemini.reset();
        gemini.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatThrownBy(() -> adapter.leerFactura(Documento.de(JPG, 100)))
                .isInstanceOf(LectorNoDisponibleException.class)
                .hasMessageContaining("límite de uso");
    }

    @Test
    void respuestaSinFormatoJsonEsLecturaFallida() {
        gemini.expect(requestTo(URL)).andRespond(withSuccess(
                respuestaConTexto("no pude leer nada"), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> adapter.leerFactura(Documento.de(JPG, 100)))
                .isInstanceOf(LecturaFallidaException.class);
    }

    @Test
    void laLlaveNuncaApareceAlImprimirLaConfiguracion() {
        var props = new GeminiProperties("secreto-123", null, null, 10);
        assertThat(props.toString()).doesNotContain("secreto-123");
    }
}
