package com.sigoc.sigoc_web.support.notificaciones.domain.ports.out;

import java.time.Instant;
import java.util.List;

/** Servicio externo de notificaciones. El sujeto identifica una cuenta, p. ej. usuario:7. */
public interface MensajeriaPort {

    boolean disponible();

    boolean vinculado(String sujeto);

    Enlace crearEnlace(String sujeto);

    void eliminarVinculo(String sujeto);

    /** La clave evita repetir el mismo aviso a la misma cuenta. */
    int enviar(List<String> sujetos, String clave, String texto);

    record Enlace(String url, Instant expiraEn) {
    }
}
