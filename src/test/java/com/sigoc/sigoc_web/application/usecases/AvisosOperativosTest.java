package com.sigoc.sigoc_web.application.usecases;

import com.sigoc.sigoc_web.domain.models.RolSistema;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.shared.kernel.exceptions.AccesoDenegadoException;
import com.sigoc.sigoc_web.modules.abastecimiento.api.ConsultaAlertasStockApi.AlertaStock;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.support.notificaciones.application.EmitirAvisosOperativos;
import com.sigoc.sigoc_web.support.notificaciones.domain.ports.out.MensajeriaPort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AvisosOperativosTest {

    private final MensajeriaPort mensajeria = mock(MensajeriaPort.class);
    private final Clock reloj = Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneOffset.UTC);

    private static ObraVista obra(int id, LocalDate fin, boolean operable) {
        return new ObraVista(id, 1, "Puente", "Cliente", BigDecimal.TEN, null, fin, "En ejecución", true, operable);
    }

    private EmitirAvisosOperativos avisos() {
        return new EmitirAvisosOperativos(mensajeria,
                roles -> roles.equals(Set.of(RolSistema.GERENTE)) ? List.of(2) : List.of(2, 5),
                () -> List.of(new AlertaStock(7, "Cemento", new BigDecimal("3"), new BigDecimal("10"), "bls")),
                () -> List.of(obra(1, LocalDate.of(2026, 11, 30), true), obra(2, LocalDate.of(2026, 12, 5), true),
                        obra(3, LocalDate.of(2026, 1, 1), false), obra(4, null, true)),
                reloj);
    }

    @Test
    void avisaStockAlAlmacenYPlazoVencidoSoloAGerencia() {
        when(mensajeria.disponible()).thenReturn(true);
        when(mensajeria.enviar(anyList(), anyString(), anyString())).thenReturn(1);

        assertEquals(2, avisos().emitir());

        verify(mensajeria).enviar(List.of("usuario:2", "usuario:5"), "stock:7:2026-12-05",
                "SIGOC: stock bajo de Cemento: 3 bls (mínimo 10).");
        verify(mensajeria).enviar(List.of("usuario:2"), "obra-plazo:1:2026-11-30",
                "SIGOC: la obra Puente superó su fecha de fin planificada (2026-11-30).");
        verify(mensajeria, times(2)).enviar(anyList(), anyString(), anyString());
    }

    @Test
    void elEnvioAPedidoRepiteLasAlertasConUnaClavePorMinuto() {
        when(mensajeria.disponible()).thenReturn(true);
        when(mensajeria.enviar(anyList(), anyString(), anyString())).thenReturn(1);

        assertEquals(2, avisos().emitirAhora(actor(RolSistema.GERENTE)));

        verify(mensajeria).enviar(anyList(), eq("stock:7:2026-12-05:manual-202612051500"), anyString());
        verify(mensajeria).enviar(anyList(), eq("obra-plazo:1:2026-11-30:manual-202612051500"), anyString());
    }

    @Test
    void soloGerenciaPuedeEnviarAlertasAPedido() {
        assertThrows(AccesoDenegadoException.class, () -> avisos().emitirAhora(actor(RolSistema.CONTADOR)));
        verifyNoInteractions(mensajeria);
    }

    @Test
    void elAvisoDePagoNoIncluyeMontos() {
        when(mensajeria.disponible()).thenReturn(true);
        when(mensajeria.enviar(anyList(), anyString(), anyString())).thenReturn(2);

        assertEquals(2, avisos().pagoRegistrado(31, "Puente"));

        verify(mensajeria).enviar(List.of("usuario:2", "usuario:5"), "pago:31",
                "SIGOC: se registró un pago de la obra Puente. Revisa el detalle en Pasarela de Pagos.");
    }

    private static UsuarioSesion actor(RolSistema rol) {
        return new UsuarioSesion(2, "prueba", "Prueba", rol, false);
    }

    @Test
    void sinServicioConfiguradoNoConsultaNada() {
        assertEquals(0, avisos().emitir());
        verify(mensajeria, never()).enviar(anyList(), anyString(), anyString());
    }
}
