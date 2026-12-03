package com.sigoc.sigoc_web.modules.personal.domain.ports.out;

import com.sigoc.sigoc_web.modules.personal.domain.models.RetoVida;

import java.util.Optional;

public interface RetoVidaPort {

    void guardar(RetoVida reto);

    /** Entrega el reto una sola vez; las siguientes llamadas devuelven vacío. */
    Optional<RetoVida> consumir(String idReto);
}
