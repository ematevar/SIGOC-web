package com.sigoc.inteligencia.application;

import com.sigoc.inteligencia.application.port.out.LectorDocumentoPort;
import com.sigoc.inteligencia.application.service.LeerFacturaService;
import com.sigoc.inteligencia.domain.exception.DocumentoInvalidoException;
import com.sigoc.inteligencia.domain.exception.LectorNoDisponibleException;
import com.sigoc.inteligencia.domain.model.Documento;
import com.sigoc.inteligencia.domain.model.FacturaLeida;
import com.sigoc.inteligencia.domain.service.VerificadorFactura;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LeerFacturaServiceTest {

    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0};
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
        var servicio = new LeerFacturaService(lector, new VerificadorFactura(), RELOJ, 1000);

        assertThatThrownBy(() -> servicio.leer(JPG)).isInstanceOf(LectorNoDisponibleException.class);
        assertThat(lector.llamadas).isZero();
    }

    @Test
    void unArchivoInvalidoNoLlegaALaIa() {
        var lector = new LectorFalso(true);
        var servicio = new LeerFacturaService(lector, new VerificadorFactura(), RELOJ, 1000);

        assertThatThrownBy(() -> servicio.leer("texto".getBytes())).isInstanceOf(DocumentoInvalidoException.class);
        assertThat(lector.llamadas).isZero();
    }

    @Test
    void loLeidoSiempreSaleRevisadoConAdvertencias() {
        var lector = new LectorFalso(true);
        var servicio = new LeerFacturaService(lector, new VerificadorFactura(), RELOJ, 1000);

        FacturaLeida resultado = servicio.leer(JPG);

        assertThat(lector.llamadas).isEqualTo(1);
        assertThat(resultado.advertencias()).contains("No se pudo leer el RUC del emisor.");
    }
}
