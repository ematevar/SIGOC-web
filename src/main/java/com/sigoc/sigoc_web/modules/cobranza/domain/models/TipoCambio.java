package com.sigoc.sigoc_web.modules.cobranza.domain.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TipoCambio {
    @lombok.Getter @lombok.Setter
    private Integer idTipoCambio;
    @lombok.Getter @lombok.Setter
    private String monedaOrigen;
    @lombok.Getter @lombok.Setter
    private String monedaDestino;
    @lombok.Getter @lombok.Setter
    private BigDecimal valor;
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaActualizacion;
    @lombok.Getter @lombok.Setter
    private Integer idUsuarioRegistro;

    public TipoCambio() {
    }

    public TipoCambio(Integer idTipoCambio, String monedaOrigen, String monedaDestino, BigDecimal valor,
                      LocalDateTime fechaActualizacion, Integer idUsuarioRegistro) {
        this.idTipoCambio = idTipoCambio;
        this.monedaOrigen = monedaOrigen;
        this.monedaDestino = monedaDestino;
        this.valor = valor;
        this.fechaActualizacion = fechaActualizacion;
        this.idUsuarioRegistro = idUsuarioRegistro;
    }

}
