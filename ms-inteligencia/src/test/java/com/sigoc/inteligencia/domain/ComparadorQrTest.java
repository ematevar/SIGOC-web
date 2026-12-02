package com.sigoc.inteligencia.domain;

import com.sigoc.inteligencia.domain.model.DatosQrSunat;
import com.sigoc.inteligencia.domain.model.FacturaLeida;
import com.sigoc.inteligencia.domain.model.VerificacionQr;
import com.sigoc.inteligencia.domain.service.ComparadorQr;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ComparadorQrTest {

    private static final DatosQrSunat QR = DatosQrSunat
            .interpretar("20601234565|01|F001|245|732.60|4802.60|2026-11-28").orElseThrow();
    private final ComparadorQr comparador = new ComparadorQr();

    private static FacturaLeida leida(String ruc, String serie, LocalDate fecha, String igv, String total) {
        return new FacturaLeida(ruc, "DISTRIBUIDORA", "FACTURA", serie, fecha, "PEN", List.of(),
                new BigDecimal("4070.00"), igv == null ? null : new BigDecimal(igv),
                total == null ? null : new BigDecimal(total), List.of("aviso previo"));
    }

    @Test
    void siTodoCoincideQuedaVerificadoYNoAgregaAvisos() {
        var r = comparador.comparar(
                leida("20601234565", "F001-000245", LocalDate.of(2026, 11, 28), "732.6", "4802.60"), QR);

        assertThat(r.verificacionQr()).isEqualTo(VerificacionQr.COINCIDE);
        assertThat(r.advertencias()).containsExactly("aviso previo");
    }

    @Test
    void siElTotalNoCoincideAvisaConAmbosMontos() {
        var r = comparador.comparar(
                leida("20601234565", "F001-000245", LocalDate.of(2026, 11, 28), "732.60", "4820.60"), QR);

        assertThat(r.verificacionQr()).isEqualTo(VerificacionQr.NO_COINCIDE);
        assertThat(r.advertencias()).containsExactly("aviso previo",
                "El QR dice total 4802.60, pero la IA leyó 4820.60. Revisa la foto.");
        assertThat(r.total()).isEqualByComparingTo("4820.60");
    }

    @Test
    void avisaCadaDatoDistintoODesconocido() {
        var r = comparador.comparar(leida("20601234566", "F001-000254", null, null, "4802.60"), QR);

        assertThat(r.verificacionQr()).isEqualTo(VerificacionQr.NO_COINCIDE);
        assertThat(r.advertencias()).contains(
                "El QR dice RUC 20601234565, pero la IA leyó 20601234566. Revisa la foto.",
                "El QR dice F001-000245, pero la IA leyó F001-000254. Revisa la foto.",
                "La IA no leyó la fecha de emisión; según el QR es 2026-11-28.",
                "La IA no leyó el IGV; según el QR es 732.60.");
    }

    @Test
    void siLaIaNoLeyoLaSerieLaSugiereDesdeElQr() {
        var r = comparador.comparar(
                leida("20601234565", null, LocalDate.of(2026, 11, 28), "732.60", "4802.60"), QR);

        assertThat(r.advertencias()).contains("La IA no leyó la serie y número; según el QR es F001-000245.");
    }

    @Test
    void avisaSiElTipoDeComprobanteDifiere() {
        var boleta = new FacturaLeida("20601234565", null, "BOLETA", "F001-245", LocalDate.of(2026, 11, 28),
                "PEN", List.of(), null, new BigDecimal("732.60"), new BigDecimal("4802.60"), List.of());

        var r = comparador.comparar(boleta, QR);

        assertThat(r.advertencias()).containsExactly("El QR dice que es FACTURA, pero la IA leyó BOLETA.");
    }
}
