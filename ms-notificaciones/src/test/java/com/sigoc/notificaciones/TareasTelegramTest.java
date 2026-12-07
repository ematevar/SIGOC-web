package com.sigoc.notificaciones;

import com.sigoc.notificaciones.application.port.MensajeriaPort;
import com.sigoc.notificaciones.application.port.BandejaTelegramPort;
import com.sigoc.notificaciones.infrastructure.telegram.TareasTelegram;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.time.Clock;

import static org.mockito.Mockito.*;

class TareasTelegramTest {
    @Test
    void noConfirmaUnMensajeSiFallaLaPersistencia() {
        var canal = mock(MensajeriaPort.class);
        var bandeja = mock(BandejaTelegramPort.class);
        when(canal.configurada()).thenReturn(true);
        when(canal.recibir(anyLong())).thenReturn(List.of(
                new MensajeriaPort.Actualizacion(42, 100, true, "/stop")));
        doThrow(new IllegalStateException()).when(bandeja).guardar(any());
        var tareas = new TareasTelegram(canal, bandeja, null, null, Clock.systemUTC(), true);

        tareas.recibir();
        tareas.recibir();

        verify(canal, times(2)).recibir(0);
    }
}
