package com.sigoc.sigoc_web.modules.personal.infrastructure.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "plantilla_facial", indexes = @Index(name = "idx_plantilla_empleado_activo", columnList = "id_empleado, activo"))
public class PlantillaFacialEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_plantilla")
    @lombok.Getter @lombok.Setter
    private Integer idPlantilla;

    @Column(name = "id_empleado", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idEmpleado;

    /** Vector cifrado; null cuando la plantilla fue revocada. */
    @Column(name = "embedding_cifrado", length = 1024)
    @lombok.Getter @lombok.Setter
    private byte[] embeddingCifrado;

    @Column(name = "modelo", nullable = false, length = 40)
    @lombok.Getter @lombok.Setter
    private String modelo;

    @Column(name = "calidad", nullable = false, precision = 5, scale = 4)
    @lombok.Getter @lombok.Setter
    private BigDecimal calidad;

    @Column(name = "fecha_consentimiento", nullable = false)
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaConsentimiento;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public PlantillaFacialEntity() {
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

}
