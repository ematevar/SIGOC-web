package com.sigoc.notificaciones.application.service;

import com.sigoc.notificaciones.application.port.BandejaTelegramPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** El efecto de /start o /stop y su confirmación local se guardan juntos, sin HTTP en la transacción. */
@Service
public class ProcesarTelegramService {
    private final BandejaTelegramPort bandeja;
    private final VinculoService vinculos;
    private final Clock reloj;

    public ProcesarTelegramService(BandejaTelegramPort bandeja, VinculoService vinculos, Clock reloj) {
        this.bandeja = bandeja;
        this.vinculos = vinculos;
        this.reloj = reloj;
    }

    @Transactional
    public Resultado procesarSiguiente() {
        var primero = bandeja.primero();
        if (primero.isEmpty() || primero.get().bloqueado()
                || reloj.instant().isBefore(primero.get().proximoIntento())) {
            return new Resultado(false, 0, null);
        }
        var mensaje = primero.get().mensaje();
        try {
            String respuesta = vinculos.aplicar(mensaje);
            bandeja.completar(mensaje.id());
            return new Resultado(true, mensaje.chatId(), respuesta);
        } catch (RuntimeException e) {
            throw new MensajeFallido(mensaje.id(), e);
        }
    }

    public record Resultado(boolean procesado, long chatId, String respuesta) { }

    public static class MensajeFallido extends RuntimeException {
        private final long id;

        public MensajeFallido(long id, RuntimeException causa) {
            super("No se pudo procesar la entrada Telegram " + id, causa);
            this.id = id;
        }

        public long id() { return id; }
    }
}
