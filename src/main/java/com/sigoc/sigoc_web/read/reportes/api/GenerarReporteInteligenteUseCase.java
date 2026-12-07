package com.sigoc.sigoc_web.read.reportes.api;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;

import java.util.List;

public interface GenerarReporteInteligenteUseCase {

    Resultado generar(UsuarioSesion actor, TipoReporteInteligente tipo);

    byte[] exportar(UsuarioSesion actor, TipoReporteInteligente tipo, FormatoExportacion formato);

    /** Las notas dicen cómo leer el resultado: método, límites y atribuciones. */
    record Resultado(Reporte reporte, List<String> notas) {
    }
}
