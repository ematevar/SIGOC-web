package com.sigoc.sigoc_web.read.reportes.domain.ports.out;

import com.sigoc.sigoc_web.read.reportes.api.FormatoExportacion;
import com.sigoc.sigoc_web.read.reportes.api.Reporte;

public interface ExportadorReportePort {
    byte[] exportar(Reporte reporte, FormatoExportacion formato);
}
