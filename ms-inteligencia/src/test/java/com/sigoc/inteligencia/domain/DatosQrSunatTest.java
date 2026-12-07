package com.sigoc.inteligencia.domain;

import com.sigoc.inteligencia.domain.model.DatosQrSunat;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DatosQrSunatTest {

    @Test
    void interpretaElQrDeUnaFacturaElectronica() {
        var qr = DatosQrSunat.interpretar(
                "20601234565|01|F001|000245|732.60|4802.60|2026-11-28|6|20131312955|aGFzaA==|").orElseThrow();

        assertThat(qr.rucEmisor()).isEqualTo("20601234565");
        assertThat(qr.tipoComprobante()).isEqualTo("FACTURA");
        assertThat(qr.serieNumero()).isEqualTo("F001-000245");
        assertThat(qr.igv()).isEqualByComparingTo("732.60");
        assertThat(qr.total()).isEqualByComparingTo("4802.60");
        assertThat(qr.fechaEmision()).isEqualTo(LocalDate.of(2026, 11, 28));
    }

    @Test
    void aceptaBoletaFechaPeruanaYNumeroSinCeros() {
        var qr = DatosQrSunat.interpretar("20548712395|03|b001|1532|83.88|549.88|15/11/2026").orElseThrow();

        assertThat(qr.tipoComprobante()).isEqualTo("BOLETA");
        assertThat(qr.serieNumero()).isEqualTo("B001-001532");
        assertThat(qr.fechaEmision()).isEqualTo(LocalDate.of(2026, 11, 15));
    }

    @Test
    void unMontoOFechaIlegibleQuedaVacioSinDescartarElResto() {
        var qr = DatosQrSunat.interpretar("20601234565|01|F001|245|abc||mañana").orElseThrow();

        assertThat(qr.igv()).isNull();
        assertThat(qr.total()).isNull();
        assertThat(qr.fechaEmision()).isNull();
        assertThat(qr.rucEmisor()).isEqualTo("20601234565");
    }

    @Test
    void ignoraQrQueNoSonDeSunat() {
        assertThat(DatosQrSunat.interpretar("https://ferreteria.pe/promo")).isEmpty();
        assertThat(DatosQrSunat.interpretar("123|01|F001|245|1|2|2026-11-28")).isEmpty();
        assertThat(DatosQrSunat.interpretar("20601234565|01|F0-1|245|1|2|2026-11-28")).isEmpty();
        assertThat(DatosQrSunat.interpretar("20601234565|01|F001|245")).isEmpty();
        assertThat(DatosQrSunat.interpretar(null)).isEmpty();
        assertThat(DatosQrSunat.interpretar("2".repeat(2000))).isEmpty();
    }

    @Test
    void tipoDesconocidoNoSeInventa() {
        var qr = DatosQrSunat.interpretar("20601234565|07|FC01|12|1.80|11.80|2026-11-28").orElseThrow();

        assertThat(qr.tipoComprobante()).isNull();
        assertThat(qr.total()).isEqualTo(new BigDecimal("11.80"));
    }
}
