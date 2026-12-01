package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.entities;
import com.sigoc.sigoc_web.support.auditoria.api.Auditable;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;

import java.time.LocalDateTime;

/**
 * Superclase JPA para entidades con columnas de auditoría id_usuario_registro y fecha_registro.
 */
@MappedSuperclass
@EntityListeners(AuditoriaEntityListener.class)
public abstract class EntidadAuditable implements Auditable {

    @Column(name = "id_usuario_registro")
    @lombok.Getter @lombok.Setter
    private Integer idUsuarioRegistro;

    @Column(name = "fecha_registro")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaRegistro;

}
