package com.sigoc.inteligencia.domain;

import com.sigoc.inteligencia.domain.model.FacturaLeida;
import com.sigoc.inteligencia.domain.model.ItemFactura;
import com.sigoc.inteligencia.domain.service.VerificadorFactura;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VerificadorFacturaTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 2);
    private final VerificadorFactura verificador = new VerificadorFactura();

    private static FacturaLeida factura(String ruc, String serie, LocalDate fecha, List<ItemFactura> items,
                                        String subtotal, String igv, String total) {
        return new FacturaLeida(ruc, "Ferretería Los Andes SAC", "FACTURA", serie, fecha, "PEN", items,
                subtotal == null ? null : new BigDecimal(subtotal),
                igv == null ? null : new BigDecimal(igv),
                total == null ? null : new BigDecimal(total), null);
    }

    private static ItemFactura item(String desc, String cant, String precio, String importe) {
        return new ItemFactura(desc, "und", new BigDecimal(cant), new BigDecimal(precio), new BigDecimal(importe));
    }

    @Test
    void facturaCorrectaNoTieneAdvertencias() {
        var f = factura("20131312955", "F001-000245", LocalDate.of(2026, 11, 28),
                List.of(item("Cemento Portland", "100", "26.50", "2650.00"),
                        item("Fierro 1/2", "40", "28.00", "1120.00")),
                "3770.00", "678.60", "4448.60");

        assertThat(verificador.verificar(f, HOY).advertencias()).isEmpty();
    }

    @Test
    void avisaSiLaMonedaEstaAusenteOEnBlanco() {
        for (String moneda : new String[]{null, "", " "}) {
            var f = new FacturaLeida("20131312955", "Proveedor", "FACTURA", "F001-1", HOY, moneda,
                    List.of(item("Cemento", "1", "10", "10")), BigDecimal.TEN, null, BigDecimal.TEN, null);
            assertThat(verificador.verificar(f, HOY).advertencias())
                    .contains("No se pudo leer la moneda del comprobante.");
        }
    }

    @Test
    void rucConDigitoVerificadorIncorrectoGeneraAdvertencia() {
        var f = factura("20131312956", "F001-1", HOY, List.of(item("Arena", "1", "10", "10")), "10", "1.80", "11.80");

        assertThat(verificador.verificar(f, HOY).advertencias())
                .anyMatch(a -> a.contains("no es válido según SUNAT"));
    }

    @Test
    void camposQueNoSeLeyeronSeAvisan() {
        var f = factura(null, null, null, List.of(), null, null, null);

        assertThat(verificador.verificar(f, HOY).advertencias()).contains(
                "No se pudo leer el RUC del emisor.",
                "No se pudo leer la serie y el número del comprobante.",
                "No se pudo leer la fecha de emisión.",
                "No se leyó ningún material o servicio del comprobante.",
                "No se pudo leer el total del comprobante.");
    }

    @Test
    void fechaFuturaYMontosQueNoCuadranSeAvisan() {
        var f = factura("20131312955", "F001-000245", HOY.plusDays(3),
                List.of(item("Cemento", "10", "26.50", "300.00")),
                "300.00", "10.00", "500.00");

        assertThat(verificador.verificar(f, HOY).advertencias())
                .anyMatch(a -> a.contains("es futura"))
                .anyMatch(a -> a.contains("Línea 1: cantidad × precio"))
                .anyMatch(a -> a.contains("Subtotal + IGV no coincide"))
                .anyMatch(a -> a.contains("no es el 18 %"));
    }

    @Test
    void serieConFormatoRaroSeAvisa() {
        var f = factura("20131312955", "FACT 245", HOY, List.of(item("Arena", "1", "10", "10")), "10", "1.80", "11.80");

        assertThat(verificador.verificar(f, HOY).advertencias())
                .anyMatch(a -> a.contains("no tiene el formato esperado"));
    }
}
