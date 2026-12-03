package com.sigoc.sigoc_web.modules.personal.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "produccion_empleado")
public class ProduccionEmpleadoEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_produccion")
    @lombok.Getter @lombok.Setter
    private Integer idProduccion;

    @Column(name = "id_empleado", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idEmpleado;

    @Column(name = "id_partida", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idPartida;

    @Column(name = "fecha", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fecha;

    @Column(name = "cantidad_producida", nullable = false, precision = 10, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal cantidadProducida;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public ProduccionEmpleadoEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
