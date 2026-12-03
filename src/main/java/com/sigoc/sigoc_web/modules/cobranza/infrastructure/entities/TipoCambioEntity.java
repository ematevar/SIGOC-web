package com.sigoc.sigoc_web.modules.cobranza.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "tipo_cambio")
public class TipoCambioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tipo_cambio")
    @lombok.Getter @lombok.Setter
    private Integer idTipoCambio;

    @Column(name = "moneda_origen", nullable = false, length = 3)
    @lombok.Getter @lombok.Setter
    private String monedaOrigen;

    @Column(name = "moneda_destino", nullable = false, length = 3)
    @lombok.Getter @lombok.Setter
    private String monedaDestino;

    @Column(name = "valor", nullable = false, precision = 8, scale = 4)
    @lombok.Getter @lombok.Setter
    private BigDecimal valor;

    @Column(name = "fecha_actualizacion", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaActualizacion;

    @Column(name = "id_usuario_registro")
    @lombok.Getter @lombok.Setter
    private Integer idUsuarioRegistro;

    public TipoCambioEntity() {
    }

}
