package com.sigoc.notificaciones.application.port;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Bandeja durable propia. Nunca almacena el texto ni el token de /start en claro. */
public interface BandejaTelegramPort {
    long siguiente();

    /** Guarda el lote y su cursor en una sola transacción; admite reentregas. */
    void guardar(List<Mensaje> mensajes);

    /** Primer mensaje sin resolver, bloqueado para el procesador transaccional. */
    Optional<Pendiente> primero();

    void completar(long id);

    void registrarFallo(long id, String tipoError, Instant ahora);

    enum Comando { VINCULAR, DESVINCULAR, AYUDA, IGNORAR }

    record Mensaje(long id, long chatId, Comando comando, String tokenHash) { }

    record Pendiente(Mensaje mensaje, boolean bloqueado, Instant proximoIntento) { }
}
