package com.sigoc.sigoc_web.infrastructure.adapters;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.sigoc.sigoc_web.infrastructure.adapters.reportes.MotorCsv;
import com.sigoc.sigoc_web.infrastructure.adapters.reportes.MotorXlsx;
import com.sigoc.sigoc_web.infrastructure.adapters.reportes.MotorPdf;
import com.sigoc.sigoc_web.domain.models.FormatoExportacion;
import com.sigoc.sigoc_web.domain.models.Reporte;
import com.sigoc.sigoc_web.domain.ports.out.ExportadorReportePort;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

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

    private byte[] exportarPdf(Reporte reporte) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 28, 28, 30, 30);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPdfVersion(PdfWriter.VERSION_1_4);
            doc.open();

            Font fTitulo = new Font(Font.HELVETICA, 13, Font.BOLD, new Color(15, 23, 42));
            Font fHead = new Font(Font.HELVETICA, 8, Font.BOLD, Color.WHITE);
            Font fCell = new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(15, 23, 42));

            Paragraph title = new Paragraph("SIGOC Web — " + reporte.titulo(), fTitulo);
            title.setSpacingAfter(10f);
            doc.add(title);

            List<String> cols = reporte.columnas();
            int nCols = Math.max(1, cols.size());
            PdfPTable table = new PdfPTable(nCols);
            table.setWidthPercentage(100);
            table.setHeaderRows(1);

            for (String col : cols) {
                PdfPCell hc = new PdfPCell(new Phrase(col, fHead));
                hc.setBackgroundColor(new Color(30, 58, 138));
                hc.setPadding(5f);
                table.addCell(hc);
            }

            boolean par = false;
            for (List<Object> fila : reporte.filas()) {
                Color bg = par ? new Color(248, 250, 252) : Color.WHITE;
                for (int i = 0; i < nCols; i++) {
                    Object v = i < fila.size() ? fila.get(i) : "";
                    String txt = v == null ? "" : v.toString();
                    PdfPCell cell = new PdfPCell(new Phrase(txt, fCell));
                    cell.setBackgroundColor(bg);
                    cell.setPadding(4.5f);
                    if (v instanceof Number) {
                        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
                    }
                    table.addCell(cell);
                }
                par = !par;
            }
            if (reporte.filas().isEmpty()) {
                PdfPCell empty = new PdfPCell(new Phrase("No hay registros para los filtros seleccionados.", fCell));
                empty.setColspan(nCols);
                empty.setPadding(8f);
                table.addCell(empty);
            }

            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Error generando PDF del reporte", ex);
        }
    }

}
