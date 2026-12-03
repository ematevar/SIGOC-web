package com.sigoc.sigoc_web.support.auditoria;
import com.sigoc.sigoc_web.support.auditoria.api.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class MetadatosAuditoriaTest {
    static class Fila implements Auditable {
        LocalDateTime fecha;Integer usuario;
        public LocalDateTime getFechaRegistro(){return fecha;}
        public void setFechaRegistro(LocalDateTime value){fecha=value;}
        public Integer getIdUsuarioRegistro(){return usuario;}
        public void setIdUsuarioRegistro(Integer value){usuario=value;}
    }
    @Test void fechaLimaYActorSeCompletanSoloSiFaltan(){
        var fila=new Fila();var antes=LocalDateTime.now(ZoneId.of("America/Lima"));
        MetadatosAuditoria.completar(fila,4);var despues=LocalDateTime.now(ZoneId.of("America/Lima"));
        assertEquals(4,fila.usuario);assertFalse(fila.fecha.isBefore(antes));assertFalse(fila.fecha.isAfter(despues));
    }
    @Test void metadatosExistentesNoSeSobrescribenAlInsertar(){
        var fila=new Fila();fila.usuario=5;fila.fecha=LocalDateTime.of(2025,1,1,12,0);
        MetadatosAuditoria.completar(fila,4);
        assertEquals(5,fila.usuario);assertEquals(LocalDateTime.of(2025,1,1,12,0),fila.fecha);
    }
    @Test void tablasConIdUsuarioPropioConservanElContratoSinColumnaExtra(){
        var fila=new Auditable(){
            LocalDateTime fecha;
            public LocalDateTime getFechaRegistro(){return fecha;}
            public void setFechaRegistro(LocalDateTime value){fecha=value;}
        };
        MetadatosAuditoria.completar(fila,4);assertNotNull(fila.getFechaRegistro());assertNull(fila.getIdUsuarioRegistro());
    }
}
