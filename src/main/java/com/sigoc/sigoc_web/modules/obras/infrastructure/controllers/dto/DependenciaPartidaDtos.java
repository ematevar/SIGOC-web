package com.sigoc.sigoc_web.modules.obras.infrastructure.controllers.dto;

import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.models.TipoDependencia;
import jakarta.validation.constraints.NotNull;

public final class DependenciaPartidaDtos {

    private DependenciaPartidaDtos() {
    }

    public record CrearDependenciaRequest(
            @NotNull Integer idPartidaOrigen,
            @NotNull Integer idPartidaDestino,
            @NotNull TipoDependencia tipo,
            Integer desfaseDias
    ) {
    }

    public record DependenciaResponse(
            Integer idDependencia,
            Integer idObra,
            Integer idPartidaOrigen,
            Integer idPartidaDestino,
            String tipo,
            int desfaseDias
    ) {
        public static DependenciaResponse de(PartidaDependencia d) {
            return new DependenciaResponse(
                    d.getIdDependencia(),
                    d.getIdObra(),
                    d.getIdPartidaOrigen(),
                    d.getIdPartidaDestino(),
                    d.getTipo().name(),
                    d.getDesfaseDias()
            );
        }
    }
}
