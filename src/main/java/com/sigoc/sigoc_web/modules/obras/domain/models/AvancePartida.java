package com.sigoc.sigoc_web.modules.obras.domain.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class AvancePartida {
    @lombok.Getter @lombok.Setter
    private Integer idAvance;
    @lombok.Getter @lombok.Setter
    private Integer idPartida;
    @lombok.Getter @lombok.Setter
    private BigDecimal metradoEjecutado;
    @lombok.Getter @lombok.Setter
    private LocalDate fechaReporte;
    @lombok.Getter @lombok.Setter
    private BigDecimal porcentajeAvance;
    @lombok.Getter @lombok.Setter
    private String observaciones;
    @lombok.Getter @lombok.Setter
    private Integer idUsuario;
    @lombok.Getter @lombok.Setter
    private boolean activo;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public AvancePartida() {
    }

    public AvancePartida(Integer idAvance, Integer idPartida, LocalDate fechaReporte, BigDecimal porcentajeAvance, String observaciones, Integer idUsuario, boolean activo, LocalDateTime fechaBorrado) {
        this.idAvance = idAvance;
        this.idPartida = idPartida;
        this.fechaReporte = fechaReporte;
        this.porcentajeAvance = porcentajeAvance;
        this.observaciones = observaciones;
        this.idUsuario = idUsuario;
        this.activo = activo;
        this.fechaBorrado = fechaBorrado;
    }

}
