package com.sigoc.sigoc_web.modules.obras.domain.models;

import java.time.LocalDateTime;

public class PartidaDependencia {
    @lombok.Getter @lombok.Setter
    private Integer idDependencia;
    @lombok.Getter @lombok.Setter
    private Integer idObra;
    @lombok.Getter @lombok.Setter
    private Integer idPartidaOrigen;
    @lombok.Getter @lombok.Setter
    private Integer idPartidaDestino;
    @lombok.Getter @lombok.Setter
    private TipoDependencia tipo;
    @lombok.Getter @lombok.Setter
    private int desfaseDias;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public PartidaDependencia() {
    }

    public PartidaDependencia(Integer idDependencia, Integer idObra, Integer idPartidaOrigen,
                              Integer idPartidaDestino, TipoDependencia tipo, int desfaseDias,
                              boolean activo, LocalDateTime fechaBorrado) {
        this.idDependencia = idDependencia;
        this.idObra = idObra;
        this.idPartidaOrigen = idPartidaOrigen;
        this.idPartidaDestino = idPartidaDestino;
        this.tipo = tipo;
        this.desfaseDias = desfaseDias;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }
}
