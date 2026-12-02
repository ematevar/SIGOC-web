package com.sigoc.inteligencia.application;

import com.sigoc.inteligencia.application.port.out.LectorDocumentoPort;
import com.sigoc.inteligencia.application.port.out.LectorQrPort;
import com.sigoc.inteligencia.application.service.LeerFacturaService;
import com.sigoc.inteligencia.domain.exception.DocumentoInvalidoException;
import com.sigoc.inteligencia.domain.exception.LectorNoDisponibleException;
import com.sigoc.inteligencia.domain.model.Documento;
import com.sigoc.inteligencia.domain.model.FacturaLeida;
import com.sigoc.inteligencia.domain.model.VerificacionQr;
import com.sigoc.inteligencia.domain.service.ComparadorQr;
import com.sigoc.inteligencia.domain.service.VerificadorFactura;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LeerFacturaServiceTest {

    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0};
    private static final LectorQrPort SIN_QR = documento -> Optional.empty();
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-02T15:00:00Z"), ZoneId.of("America/Lima"));

    /** Lector falso: registra cuántas veces lo llamaron. */
    static final class LectorFalso implements LectorDocumentoPort {
        final boolean disponible;
        int llamadas;

        LectorFalso(boolean disponible) {
            this.disponible = disponible;
        }

        @Override
        public boolean disponible() {
            return disponible;
        }

        @Override
        public FacturaLeida leerFactura(Documento documento) {
            llamadas++;
            return new FacturaLeida(null, null, null, null, null, null, List.of(), null, null, null, null);
        }
    }

    @Test
    void siLaIaNoEstaConfiguradaAvisaSinLlamarla() {
        var lector = new LectorFalso(false);
        var servicio = new LeerFacturaService(lector, SIN_QR, new VerificadorFactura(), new ComparadorQr(), RELOJ, 1000);

        assertThatThrownBy(() -> servicio.leer(JPG)).isInstanceOf(LectorNoDisponibleException.class);
        assertThat(lector.llamadas).isZero();
    }

    @Test
    void unArchivoInvalidoNoLlegaALaIa() {
        var lector = new LectorFalso(true);
        var servicio = new LeerFacturaService(lector, SIN_QR, new VerificadorFactura(), new ComparadorQr(), RELOJ, 1000);

        assertThatThrownBy(() -> servicio.leer("texto".getBytes())).isInstanceOf(DocumentoInvalidoException.class);
        assertThat(lector.llamadas).isZero();
    }

    @Test
    void loLeidoSiempreSaleRevisadoConAdvertencias() {
        var lector = new LectorFalso(true);
        var servicio = new LeerFacturaService(lector, SIN_QR, new VerificadorFactura(), new ComparadorQr(), RELOJ, 1000);

        FacturaLeida resultado = servicio.leer(JPG);

        assertThat(lector.llamadas).isEqualTo(1);
        assertThat(resultado.advertencias()).contains("No se pudo leer el RUC del emisor.");
    }

    /** Lector que devuelve la factura de ejemplo, leída con un total equivocado. */
    private static LectorDocumentoPort iaQueSeEquivocaEnElTotal() {
        return new LectorDocumentoPort() {
            @Override
            public boolean disponible() {
                return true;
            }

            @Override
            public FacturaLeida leerFactura(Documento documento) {
                return new FacturaLeida("20601234565", "DISTRIBUIDORA", "FACTURA", "F001-000245",
                        LocalDate.of(2026, 11, 28), "PEN", List.of(), new BigDecimal("4070.00"),
                        new BigDecimal("732.60"), new BigDecimal("4820.60"), null);
            }
        };
    }

    @Test
    void siLaFotoTraeQrComparaLosDatosClave() {
        LectorQrPort qr = documento -> Optional.of("20601234565|01|F001|245|732.60|4802.60|2026-11-28|");
        var servicio = new LeerFacturaService(iaQueSeEquivocaEnElTotal(), qr, new VerificadorFactura(),
                new ComparadorQr(), RELOJ, 1000);

        FacturaLeida resultado = servicio.leer(JPG);

        assertThat(resultado.verificacionQr()).isEqualTo(VerificacionQr.NO_COINCIDE);
        assertThat(resultado.advertencias())
                .contains("El QR dice total 4802.60, pero la IA leyó 4820.60. Revisa la foto.");
    }

    @Test
    void siElLectorDeQrFallaLaLecturaConIaSigue() {
        LectorQrPort roto = documento -> {
            throw new IllegalStateException("imagen rara");
        };
        var servicio = new LeerFacturaService(iaQueSeEquivocaEnElTotal(), roto, new VerificadorFactura(),
                new ComparadorQr(), RELOJ, 1000);

        FacturaLeida resultado = servicio.leer(JPG);

        assertThat(resultado.verificacionQr()).isEqualTo(VerificacionQr.SIN_QR);
        assertThat(resultado.serieNumero()).isEqualTo("F001-000245");
    }

    @Test
    void unQrQueNoEsDeSunatSeIgnora() {
        LectorQrPort promo = documento -> Optional.of("https://ferreteria.pe/promo");
        var servicio = new LeerFacturaService(iaQueSeEquivocaEnElTotal(), promo, new VerificadorFactura(),
                new ComparadorQr(), RELOJ, 1000);

        assertThat(servicio.leer(JPG).verificacionQr()).isEqualTo(VerificacionQr.SIN_QR);
    }
}
