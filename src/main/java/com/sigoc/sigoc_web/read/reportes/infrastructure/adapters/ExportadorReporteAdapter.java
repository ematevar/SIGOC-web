package com.sigoc.sigoc_web.read.reportes.infrastructure.adapters;

import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.reportes.MotorCsv;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.reportes.MotorXlsx;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.reportes.MotorPdf;
import com.sigoc.sigoc_web.read.reportes.api.FormatoExportacion;
import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ExportadorReportePort;
import org.springframework.stereotype.Component;

/**
 * Exportador en memoria a CSV (UTF-8 BOM), Excel OpenXML (.xlsx) con ancho automático
 * y PDF 1.4 completo con OpenPDF sin truncamiento de columnas (RF-16, C20).
 */
@Component
public class ExportadorReporteAdapter implements ExportadorReportePort {

    private final MotorPdf motorPdf = new MotorPdf();

    private final MotorXlsx motorXlsx = new MotorXlsx();

    private final MotorCsv motorCsv = new MotorCsv();

    @Override
    public byte[] exportar(Reporte reporte, FormatoExportacion formato) {
        return switch (formato) {
            case CSV -> motorCsv.exportar(reporte);
            case XLSX -> motorXlsx.exportar(reporte);
            case PDF -> motorPdf.exportar(reporte);
        };
    }

}
