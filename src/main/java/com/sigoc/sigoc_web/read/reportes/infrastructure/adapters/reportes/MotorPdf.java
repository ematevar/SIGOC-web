package com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.reportes;

import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Motor interno de PDF: cabecera ejecutiva SIGOC, tabla sin truncamiento y pie con fecha de generacion. */
public final class MotorPdf {
    private static final Color NAVY = new Color(15, 23, 42);         // #0F172A
    private static final Color SLATE = new Color(71, 85, 105);       // #475569
    private static final Color SLATE_CLARO = new Color(203, 213, 225); // #CBD5E1
    private static final Color BORDE_SUAVE = new Color(226, 232, 240); // #E2E8F0
    private static final Color FONDO_SUAVE = new Color(248, 250, 252); // #F8FAFC
    private static final DateTimeFormatter FECHA_HORA_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public byte[] exportar(Reporte reporte) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPdfVersion(PdfWriter.VERSION_1_4);
            doc.open();

            String generado = LocalDateTime.now().format(FECHA_HORA_FMT);

            Font fLogo = new Font(Font.HELVETICA, 14, Font.BOLD, Color.WHITE);
            Font fLogoSub = new Font(Font.HELVETICA, 8, Font.NORMAL, SLATE_CLARO);
            Font fRepTitulo = new Font(Font.HELVETICA, 11, Font.BOLD, Color.WHITE);
            Font fHead = new Font(Font.HELVETICA, 8, Font.BOLD, Color.WHITE);
            Font fCell = new Font(Font.HELVETICA, 8, Font.NORMAL, NAVY);
            Font fPie = new Font(Font.HELVETICA, 7.5f, Font.NORMAL, SLATE);

            PdfPTable headerTbl = new PdfPTable(new float[]{1f, 1.5f});
            headerTbl.setWidthPercentage(100);
            headerTbl.setSpacingAfter(12f);

            PdfPCell leftHeader = new PdfPCell();
            leftHeader.setBackgroundColor(NAVY);
            leftHeader.setBorder(Rectangle.NO_BORDER);
            leftHeader.setPaddingTop(10f);
            leftHeader.setPaddingBottom(10f);
            leftHeader.setPaddingLeft(14f);
            leftHeader.setPaddingRight(10f);
            leftHeader.addElement(new Paragraph("SIGOC", fLogo));
            leftHeader.addElement(new Paragraph("Sistema Integral de Gestión de Obras Civiles", fLogoSub));
            headerTbl.addCell(leftHeader);

            PdfPCell rightHeader = new PdfPCell();
            rightHeader.setBackgroundColor(NAVY);
            rightHeader.setBorder(Rectangle.NO_BORDER);
            rightHeader.setPaddingTop(10f);
            rightHeader.setPaddingBottom(10f);
            rightHeader.setPaddingLeft(10f);
            rightHeader.setPaddingRight(14f);
            rightHeader.setVerticalAlignment(Element.ALIGN_MIDDLE);
            Paragraph pTit = new Paragraph(reporte.titulo(), fRepTitulo);
            pTit.setAlignment(Element.ALIGN_RIGHT);
            rightHeader.addElement(pTit);
            Paragraph pGen = new Paragraph("Generado: " + generado, fLogoSub);
            pGen.setAlignment(Element.ALIGN_RIGHT);
            rightHeader.addElement(pGen);
            headerTbl.addCell(rightHeader);
            doc.add(headerTbl);

            List<String> cols = reporte.columnas();
            int nCols = Math.max(1, cols.size());
            PdfPTable table = new PdfPTable(nCols);
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            table.setSpacingAfter(10f);

            for (String col : cols) {
                PdfPCell hc = new PdfPCell(new Phrase(col, fHead));
                hc.setBackgroundColor(NAVY);
                hc.setBorder(Rectangle.NO_BORDER);
                hc.setPaddingTop(7f);
                hc.setPaddingBottom(7f);
                hc.setPaddingLeft(6f);
                hc.setPaddingRight(6f);
                table.addCell(hc);
            }

            boolean par = false;
            for (List<Object> fila : reporte.filas()) {
                Color bg = par ? FONDO_SUAVE : Color.WHITE;
                for (int i = 0; i < nCols; i++) {
                    Object v = i < fila.size() ? fila.get(i) : "";
                    String txt = v == null ? "" : v.toString();
                    PdfPCell cell = new PdfPCell(new Phrase(txt, fCell));
                    cell.setBackgroundColor(bg);
                    cell.setBorder(Rectangle.BOTTOM);
                    cell.setBorderColorBottom(BORDE_SUAVE);
                    cell.setBorderWidthBottom(0.5f);
                    cell.setPaddingTop(6f);
                    cell.setPaddingBottom(6f);
                    cell.setPaddingLeft(6f);
                    cell.setPaddingRight(6f);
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
                empty.setBackgroundColor(FONDO_SUAVE);
                empty.setBorder(Rectangle.BOTTOM);
                empty.setBorderColorBottom(BORDE_SUAVE);
                empty.setBorderWidthBottom(0.5f);
                empty.setPadding(10f);
                empty.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(empty);
            }

            doc.add(table);

            Paragraph pie = new Paragraph("SIGOC Web · Reporte ejecutivo generado el " + generado, fPie);
            pie.setAlignment(Element.ALIGN_RIGHT);
            doc.add(pie);

            doc.close();
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Error generando PDF del reporte", ex);
        }
    }
}
