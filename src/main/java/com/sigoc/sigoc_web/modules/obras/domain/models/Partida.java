package com.sigoc.sigoc_web.modules.obras.domain.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;

public class Partida {
    @lombok.Getter @lombok.Setter
    private Integer idPartida;
    @lombok.Getter @lombok.Setter
    private boolean critica;
    @lombok.Getter @lombok.Setter
    private Integer idObra;
    @lombok.Getter @lombok.Setter
    private String nombre;
    @lombok.Getter @lombok.Setter
    private String unidadMedida;
    @lombok.Getter @lombok.Setter
    private BigDecimal metradoPlanificado;
    @lombok.Getter @lombok.Setter
    private BigDecimal pesoPresupuestal;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaInicioPlan;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaFinPlan;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public Partida() {
    }

    public Partida(Integer idPartida, Integer idObra, String nombre, String unidadMedida, BigDecimal metradoPlanificado, BigDecimal pesoPresupuestal, boolean activo, LocalDateTime fechaBorrado) {
        this.idPartida = idPartida;
        this.idObra = idObra;
        this.nombre = nombre;
        this.unidadMedida = unidadMedida;
        this.metradoPlanificado = metradoPlanificado;
        this.pesoPresupuestal = pesoPresupuestal;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
