package com.sigoc.sigoc_web.support.auditoria.api;
import java.time.LocalDateTime;
import java.time.ZoneId;
/** Regla comun de autor/fecha; las anotaciones y columnas JPA son de cada propietario. */
public final class MetadatosAuditoria {
    private static final ZoneId ZONA_LIMA=ZoneId.of("America/Lima");
    private MetadatosAuditoria() {}
    public static void completar(Auditable auditable,Integer usuarioActual) {
        if(auditable.getFechaRegistro()==null)auditable.setFechaRegistro(LocalDateTime.now(ZONA_LIMA));
        if(auditable.getIdUsuarioRegistro()==null)auditable.setIdUsuarioRegistro(usuarioActual);
    }
}
