package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.entities;
import com.sigoc.sigoc_web.support.auditoria.api.Auditable;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "consumo_material")
@EntityListeners(AuditoriaEntityListener.class)
public class ConsumoMaterialEntity implements Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_consumo")
    @lombok.Getter @lombok.Setter
    private Integer idConsumo;

    @Column(name = "id_partida", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idPartida;

    @Column(name = "id_material", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idMaterial;

    @Column(name = "fecha_consumo", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDate fechaConsumo;

    @Column(name = "cantidad", nullable = false, precision = 10, scale = 2)
    @lombok.Getter @lombok.Setter
    private BigDecimal cantidad;

    @Column(name = "id_usuario", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idUsuario;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    @Column(name = "fecha_registro")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaRegistro;

    public ConsumoMaterialEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
