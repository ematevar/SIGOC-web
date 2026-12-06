package com.sigoc.notificaciones.infrastructure.telegram;

import com.sigoc.notificaciones.application.port.MensajeriaPort;
import com.sigoc.notificaciones.application.port.BandejaTelegramPort;
import com.sigoc.notificaciones.application.service.ProcesarTelegramService;
import com.sigoc.notificaciones.application.service.EnvioService;
import com.sigoc.notificaciones.application.service.VinculoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * Recibe mensajes por "long polling" (no necesita URL pública) y despacha la cola.
 * Solo debe haber una instancia activa por bot.
 */
@Component
public class TareasTelegram {

    private static final Logger LOG = LoggerFactory.getLogger(TareasTelegram.class);

    private final MensajeriaPort mensajeria;
    private final BandejaTelegramPort bandeja;
    private final ProcesarTelegramService procesador;
    private final EnvioService envios;
    private final boolean activo;
    private final Clock reloj;

    public TareasTelegram(MensajeriaPort mensajeria, BandejaTelegramPort bandeja,
                          ProcesarTelegramService procesador, EnvioService envios, Clock reloj,
                          @Value("${notificaciones.telegram.activo:true}") boolean activo) {
        this.mensajeria = mensajeria;
        this.bandeja = bandeja;
        this.procesador = procesador;
        this.envios = envios;
        this.activo = activo;
        this.reloj = reloj;
    }

    @Scheduled(fixedDelay = 2000)
    public void recibir() {
        if (!activo || !mensajeria.configurada()) {
            return;
        }
        try {
            // Solo se confirma al proveedor lo que ya quedó en la bandeja durable.
            bandeja.guardar(mensajeria.recibir(bandeja.siguiente()).stream()
                    .map(VinculoService::preparar).toList());
        } catch (RuntimeException e) {
            LOG.warn("No se pudieron recibir mensajes: {}", e.getClass().getSimpleName());
        }
    }

    @Scheduled(fixedDelay = 2000)
    public void procesar() {
        if (!activo) return;
        try {
            for (int i = 0; i < 100; i++) {
                var resultado = procesador.procesarSiguiente();
                if (!resultado.procesado()) return;
                // El commit del vínculo ya terminó. Un fallo del acuse no revierte ni repite /start o /stop.
                if (resultado.respuesta() != null) {
                    try {
                        var envio = mensajeria.enviar(resultado.chatId(), resultado.respuesta());
                        if (envio.estado() != MensajeriaPort.Estado.ENVIADO) {
                            LOG.warn("No se entregó el acuse Telegram; la operación local está confirmada");
                        }
                    } catch (RuntimeException e) {
                        LOG.warn("Acuse Telegram no disponible: {}", e.getClass().getSimpleName());
                    }
                }
            }
        } catch (ProcesarTelegramService.MensajeFallido e) {
            try {
                bandeja.registrarFallo(e.id(), e.getCause().getClass().getSimpleName(), reloj.instant());
                LOG.error("Entrada Telegram {} pendiente de recuperación; consulte telegram_entrada", e.id());
            } catch (RuntimeException falloRegistro) {
                LOG.error("No se pudo registrar el fallo Telegram {}: {}", e.id(), falloRegistro.getClass().getSimpleName());
            }
        } catch (RuntimeException e) {
            LOG.warn("Bandeja Telegram no disponible: {}", e.getClass().getSimpleName());
        }
    }

    @Scheduled(fixedDelay = 5000)
    public void despachar() {
        if (activo) {
            envios.despachar();
        }
    }
}
