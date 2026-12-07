package com.sigoc.sigoc_web.modules.finanzas.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "egreso")
public class EgresoEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_egreso")
    @lombok.Getter @lombok.Setter
    private Integer idEgreso;

    @Column(name = "id_obra", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idObra;

    @Column(name = "id_partida")
    @lombok.Getter @lombok.Setter
    private Integer idPartida;

    @Column(name = "fecha", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fecha;

    @Column(name = "tipo_egreso", nullable = false, length = 20)
    @lombok.Getter @lombok.Setter
    private String tipoEgreso;

    @Column(name = "concepto", nullable = false, length = 150)
    @lombok.Getter @lombok.Setter
    private String concepto;

    @Column(name = "monto", nullable = false, precision = 12, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal monto;

    @Column(name = "id_compra")
    @lombok.Getter @lombok.Setter
    private Integer idCompra;

    @Column(name = "id_cierre")
    @lombok.Getter @lombok.Setter
    private Integer idCierre;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public EgresoEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
