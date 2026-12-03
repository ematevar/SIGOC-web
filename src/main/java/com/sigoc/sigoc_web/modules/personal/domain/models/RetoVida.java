package com.sigoc.sigoc_web.modules.personal.domain.models;

import java.time.Instant;
import java.util.List;

/** Secuencia de poses de un solo uso. El primer paso es siempre FRENTE y sirve de referencia. */
public record RetoVida(String idReto, List<PasoVida> pasos, Integer idUsuario, Instant expiraEn) {

    public RetoVida {
        if (idReto == null || idReto.isBlank() || idUsuario == null || expiraEn == null) {
            throw new IllegalArgumentException("Reto de vida incompleto.");
        }
        if (pasos == null || pasos.size() < 2 || pasos.getFirst() != PasoVida.FRENTE) {
            throw new IllegalArgumentException("El reto debe iniciar de frente y tener al menos dos pasos.");
        }
        pasos = List.copyOf(pasos);
    }

    public boolean vigente(Instant ahora) {
        return ahora.isBefore(expiraEn);
    }
}
