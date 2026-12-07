package com.sigoc.inteligencia.infrastructure.web;

import com.sigoc.inteligencia.domain.model.FacturaLeida;
import com.sigoc.inteligencia.domain.model.VerificacionQr;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LecturaFacturaResponseTest {

    @Test
    void informaElResultadoDelQrYSiempreExigeRevision() {
        var leida = new FacturaLeida(null, null, null, null, null, null, List.of(), null, null, null, List.of())
                .conVerificacionQr(VerificacionQr.COINCIDE, List.of());

        var respuesta = LecturaFacturaResponse.de(leida);

        assertThat(respuesta.verificacionQr()).isEqualTo("COINCIDE");
        assertThat(respuesta.requiereRevision()).isTrue();
    }

    @Test
    void sinQrLoDiceExplicitamente() {
        var leida = new FacturaLeida(null, null, null, null, null, null, List.of(), null, null, null, List.of());

        assertThat(LecturaFacturaResponse.de(leida).verificacionQr()).isEqualTo("SIN_QR");
    }
}
