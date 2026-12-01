package com.sigoc.sigoc_web.infrastructure.entities;
import com.sigoc.sigoc_web.infrastructure.security.ContextoAuditoria;
import com.sigoc.sigoc_web.support.auditoria.api.Auditable;
import com.sigoc.sigoc_web.support.auditoria.api.MetadatosAuditoria;
import jakarta.persistence.PrePersist;
/** Adaptador temporal de entidades legacy; se retira al finalizar los movimientos. */
public class AuditoriaEntityListener {
    @PrePersist public void alInsertar(Object entidad) {
        if(entidad instanceof Auditable auditable)MetadatosAuditoria.completar(auditable,ContextoAuditoria.usuarioActual());
    }
}
