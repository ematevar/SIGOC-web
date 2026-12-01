package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.entities;
import com.sigoc.sigoc_web.support.auditoria.api.Auditable;
import com.sigoc.sigoc_web.support.auditoria.api.MetadatosAuditoria;
import com.sigoc.sigoc_web.support.auditoria.api.ContextoAuditoria;
import jakarta.persistence.PrePersist;
/** Adaptacion JPA propia del modulo; regla de autor/fecha compartida por contrato puro. */
public class AuditoriaEntityListener {
    @PrePersist public void alInsertar(Object entidad) {
        if(entidad instanceof Auditable auditable)MetadatosAuditoria.completar(auditable,ContextoAuditoria.usuarioActual());
    }
}
