package com.sigoc.notificaciones.application.port;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Persistencia propia del servicio: vínculos y cola de envíos. */
public interface RepositorioPort {

    void guardarToken(String sujeto, String hashToken, Instant expira);

    /** Asocia el chat y quema el token en una sola operación. Vacío si no existe o venció. */
    Optional<String> consumirToken(String hashToken, long chatId, Instant ahora);

    Optional<Long> chatDe(String sujeto);

    void eliminarVinculo(String sujeto);

    void eliminarChat(long chatId);

    /** Falso si ese destinatario ya tenía un envío con la misma clave. */
    boolean encolar(String sujeto, String clave, String texto, Instant ahora);

    List<Envio> pendientes(Instant ahora, int maximo);

    /** Cuenta el intento antes del HTTP y reserva una espera recuperable tras una caída. */
    boolean reservarIntento(long id, int intentosEsperados, Instant ahora, Instant recuperarDesde);

    void marcar(long id, String estado, int intentos, Instant proximoIntento);

    record Envio(long id, String sujeto, String texto, int intentos) {
    }
}
