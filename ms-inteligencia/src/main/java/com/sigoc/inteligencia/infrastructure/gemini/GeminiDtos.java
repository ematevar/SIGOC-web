package com.sigoc.inteligencia.infrastructure.gemini;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.List;

/** Formas JSON propias de la API de Gemini. No salen de este paquete. */
final class GeminiDtos {

    private GeminiDtos() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Respuesta(List<Candidato> candidates, Retroalimentacion promptFeedback) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Candidato(Contenido content, String finishReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Contenido(List<Parte> parts) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Parte(String text) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Retroalimentacion(String blockReason) {
    }

    /** Lo que pedimos a Gemini que devuelva (ver ESQUEMA en GeminiLectorAdapter). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record FacturaIa(
            Boolean esComprobante,
            String rucEmisor,
            String razonSocialEmisor,
            String tipoComprobante,
            String serieNumero,
            String fechaEmision,
            String moneda,
            List<ItemIa> items,
            BigDecimal subtotal,
            BigDecimal igv,
            BigDecimal total
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ItemIa(String descripcion, String unidad, BigDecimal cantidad, BigDecimal precioUnitario, BigDecimal importe) {
    }
}
