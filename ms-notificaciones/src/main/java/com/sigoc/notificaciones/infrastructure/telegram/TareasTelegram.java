package com.sigoc.notificaciones.infrastructure.telegram;

import com.sigoc.notificaciones.application.port.MensajeriaPort;
import com.sigoc.notificaciones.application.service.EnvioService;
import com.sigoc.notificaciones.application.service.VinculoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Recibe mensajes por "long polling" (no necesita URL pública) y despacha la cola.
 * Solo debe haber una instancia activa por bot.
 */
@Component
public class TareasTelegram {

    private static final Logger LOG = LoggerFactory.getLogger(TareasTelegram.class);

    private final MensajeriaPort mensajeria;
    private final VinculoService vinculos;
    private final EnvioService envios;
    private final boolean activo;
    private long siguiente;

    public TareasTelegram(MensajeriaPort mensajeria, VinculoService vinculos, EnvioService envios,
                          @Value("${notificaciones.telegram.activo:true}") boolean activo) {
        this.mensajeria = mensajeria;
        this.vinculos = vinculos;
        this.envios = envios;
        this.activo = activo;
    }

    @Scheduled(fixedDelay = 2000)
    public void recibir() {
        if (!activo || !mensajeria.configurada()) {
            return;
        }
        try {
            for (MensajeriaPort.Actualizacion actualizacion : mensajeria.recibir(siguiente)) {
                // Se avanza antes de procesar: un mensaje defectuoso no bloquea a los siguientes.
                siguiente = actualizacion.id() + 1;
                vinculos.procesar(actualizacion);
            }
        } catch (RuntimeException e) {
            LOG.warn("No se pudieron recibir mensajes: {}", e.getClass().getSimpleName());
        }
    }

    @Scheduled(fixedDelay = 5000)
    public void despachar() {
        if (activo) {
            envios.despachar();
        }
    }
}
