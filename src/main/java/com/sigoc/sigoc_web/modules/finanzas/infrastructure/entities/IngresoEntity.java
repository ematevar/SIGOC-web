package com.sigoc.sigoc_web.modules.finanzas.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "ingreso")
public class IngresoEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_ingreso")
    @lombok.Getter @lombok.Setter
    private Integer idIngreso;

    @Column(name = "id_obra", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idObra;

    @Column(name = "id_pago", unique = true)
    @lombok.Getter @lombok.Setter
    private Integer idPago;

    @Column(name = "fecha", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fecha;

    @Column(name = "concepto", nullable = false, length = 150)
    @lombok.Getter @lombok.Setter
    private String concepto;

    @Column(name = "monto", nullable = false, precision = 12, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal monto;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public IngresoEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
