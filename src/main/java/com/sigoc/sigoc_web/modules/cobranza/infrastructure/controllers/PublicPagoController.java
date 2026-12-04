package com.sigoc.sigoc_web.modules.cobranza.infrastructure.controllers;

import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.GestionarCobranzaUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.GestionarCobranzaUseCase.DetalleEnlacePublico;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.GestionarComprobanteUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoExternoUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoExternoUseCase.OrdenPagoExterno;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoTarjetaUseCase;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.controllers.dto.FacturacionPagosDtos.PagoResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.beans.factory.annotation.Value;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import java.net.URI;

/**
 * CU-19, CU-20, CU-22, CU-24: Portal público de pago identificado por token de 72 horas.
 */
@RestController
@RequestMapping("/api/public/pagos/{codigoPago}")
public class PublicPagoController {

    private final URI origenConfiable;
    private final GestionarCobranzaUseCase gestionarCobranza;
    private final ProcesarPagoExternoUseCase procesarPagoExterno;
    private final ProcesarPagoTarjetaUseCase procesarPagoTarjeta;
    private final GestionarComprobanteUseCase gestionarComprobante;

    public PublicPagoController(GestionarCobranzaUseCase gestionarCobranza,
                                ProcesarPagoExternoUseCase procesarPagoExterno,
                                ProcesarPagoTarjetaUseCase procesarPagoTarjeta,
                                GestionarComprobanteUseCase gestionarComprobante,
                                @Value("${sigoc.web.base-url:http://localhost:8080}") String baseUrl,
                                @Value("${sigoc.web.exigir-https:false}") boolean exigirHttps) {
        this.origenConfiable = URI.create(baseUrl);
        if (origenConfiable.getHost() == null || origenConfiable.getUserInfo() != null
                || origenConfiable.getRawQuery() != null || origenConfiable.getFragment() != null
                || !("https".equals(origenConfiable.getScheme()) || (!exigirHttps && "http".equals(origenConfiable.getScheme())))) {
            throw new IllegalArgumentException("APP_BASE_URL debe ser un origen HTTP(S) confiable; HTTPS es obligatorio con el perfil seguro.");
        }
        this.gestionarCobranza = gestionarCobranza;
        this.procesarPagoExterno = procesarPagoExterno;
        this.procesarPagoTarjeta = procesarPagoTarjeta;
        this.gestionarComprobante = gestionarComprobante;
    }

    @GetMapping
    public DetalleEnlacePublico detalle(@PathVariable String codigoPago) {
        return gestionarCobranza.consultarEnlacePublico(codigoPago);
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> pdfPublico(@PathVariable String codigoPago) {
        GestionarComprobanteUseCase.ResultadoPdf pdf = gestionarComprobante.generarPdfPublico(codigoPago);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + pdf.nombreArchivo() + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf.contenido());
    }

    @PostMapping("/simulada")
    public PagoResponse pagarTarjetaSimulada(@PathVariable String codigoPago,
                                             @Valid @RequestBody CobroTarjetaRequest body) {
        return PagoResponse.de(procesarPagoTarjeta.cobrarTarjetaPublica(
                codigoPago, body.numeroTarjeta(), body.titular(), body.vencimiento(), body.cvv()));
    }

    @PostMapping("/paypal/orden")
    public OrdenPagoExterno crearOrdenPayPal(@PathVariable String codigoPago) {
        String baseUrl = UriComponentsBuilder.fromUri(origenConfiable)
                .pathSegment("pago", codigoPago)
                .build().encode()
                .toUriString();
        return procesarPagoExterno.crearOrdenPublica(
                codigoPago,
                baseUrl + "?paypalResultado=ok",
                baseUrl + "?paypalResultado=cancelado");
    }

    @PostMapping("/paypal/capturar")
    public PagoResponse capturarOrdenPayPal(@PathVariable String codigoPago,
                                            @Valid @RequestBody CapturaPayPalRequest body) {
        return PagoResponse.de(procesarPagoExterno.capturarPublico(codigoPago, body.idOrdenExterna()));
    }

    public record CobroTarjetaRequest(
            @NotBlank @Size(max=23) String numeroTarjeta,
            @NotBlank @Size(max=120) String titular,
            @NotBlank @Size(max=7) String vencimiento,
            @NotBlank @Size(max=4) String cvv
    ) {
    }

    public record CapturaPayPalRequest(@NotBlank @Size(max=64) @Pattern(regexp="[A-Za-z0-9_-]+") String idOrdenExterna) {
    }
}
