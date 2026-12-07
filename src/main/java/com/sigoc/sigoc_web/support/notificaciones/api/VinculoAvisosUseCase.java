package com.sigoc.sigoc_web.support.notificaciones.api;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;

/**
 * Cada persona gestiona solo el vínculo de su propia cuenta: el destinatario sale de la
 * sesión y nunca de la petición.
 */
public interface VinculoAvisosUseCase {

    Estado estado(UsuarioSesion actor);

    Enlace vincular(UsuarioSesion actor);

    void desvincular(UsuarioSesion actor);

    /** Falso si la cuenta todavía no tiene un chat vinculado. */
    boolean enviarPrueba(UsuarioSesion actor);

    record Estado(boolean disponible, boolean vinculado) {
    }

    record Enlace(String url, java.time.Instant expiraEn) {
    }
}
