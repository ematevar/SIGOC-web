package com.sigoc.sigoc_web.infrastructure.adapters;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.sigoc.sigoc_web.domain.models.FormatoExportacion;
import com.sigoc.sigoc_web.domain.models.Reporte;
import com.sigoc.sigoc_web.domain.ports.out.ExportadorReportePort;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Exportador en memoria a CSV (UTF-8 BOM), Excel OpenXML (.xlsx) con ancho automático
 * y PDF 1.4 completo con OpenPDF sin truncamiento de columnas (RF-16, C20).
 */
@Component
public class ExportadorReporteAdapter implements ExportadorReportePort {

    @Override
    public byte[] exportar(Reporte reporte, FormatoExportacion formato) {
        return switch (formato) {
            case CSV -> exportarCsv(reporte);
            case XLSX -> exportarXlsx(reporte);
            case PDF -> exportarPdf(reporte);
        };
    }

    private byte[] exportarCsv(Reporte reporte) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append(reporte.columnas().stream().map(this::csv).collect(Collectors.joining(","))).append("\n");
        for (List<Object> row : reporte.filas()) {
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(csv(row.get(i) == null ? "" : row.get(i).toString()));
            }
            sb.append("\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] exportarXlsx(Reporte reporte) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {

            escribirEntradaZip(zos, "[Content_Types].xml",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                    + "</Types>");

            escribirEntradaZip(zos, "_rels/.rels",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>");

            escribirEntradaZip(zos, "xl/workbook.xml",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                    + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                    + "<sheets><sheet name=\"Reporte SIGOC\" sheetId=\"1\" r:id=\"rId1\"/></sheets>"
                    + "</workbook>");

            escribirEntradaZip(zos, "xl/_rels/workbook.xml.rels",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                    + "</Relationships>");

            List<String> cols = reporte.columnas();
            int[] anchos = new int[cols.size()];
            for (int c = 0; c < cols.size(); c++) {
                anchos[c] = Math.max(12, Math.min(48, cols.get(c).length() + 4));
            }
            for (List<Object> fila : reporte.filas()) {
                for (int c = 0; c < fila.size() && c < anchos.length; c++) {
                    String txt = fila.get(c) == null ? "" : fila.get(c).toString();
                    anchos[c] = Math.max(anchos[c], Math.min(54, txt.length() + 4));
                }
            }

            StringBuilder sheet = new StringBuilder();
            sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
                 .append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
            if (anchos.length > 0) {
                sheet.append("<cols>");
                for (int c = 0; c < anchos.length; c++) {
                    sheet.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1)
                         .append("\" width=\"").append(anchos[c]).append("\" customWidth=\"1\"/>");
                }
                sheet.append("</cols>");
            }
            sheet.append("<sheetData>");

            sheet.append("<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>")
                 .append(escaparXml(reporte.titulo()))
                 .append("</t></is></c></row>");

            sheet.append("<row r=\"2\">");
            for (int c = 0; c < cols.size(); c++) {
                String ref = columnaExcel(c) + "2";
                sheet.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t>")
                     .append(escaparXml(cols.get(c)))
                     .append("</t></is></c>");
            }
            sheet.append("</row>");

            int rowNum = 3;
            for (List<Object> fila : reporte.filas()) {
                sheet.append("<row r=\"").append(rowNum).append("\">");
                for (int c = 0; c < fila.size(); c++) {
                    String ref = columnaExcel(c) + rowNum;
                    Object val = fila.get(c);
                    if (val instanceof Number num) {
                        sheet.append("<c r=\"").append(ref).append("\" t=\"n\"><v>")
                             .append(num)
                             .append("</v></c>");
                    } else {
                        String txt = val == null ? "" : val.toString();
                        sheet.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t>")
                             .append(escaparXml(txt))
                             .append("</t></is></c>");
                    }
                }
                sheet.append("</row>");
                rowNum++;
            }
            sheet.append("</sheetData></worksheet>");
            escribirEntradaZip(zos, "xl/worksheets/sheet1.xml", sheet.toString());
            zos.finish();
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Error generando archivo XLSX", ex);
        }
    }

    private static final Color NAVY = new Color(15, 23, 42);         // #0F172A
    private static final Color SLATE = new Color(71, 85, 105);       // #475569
    private static final Color SLATE_CLARO = new Color(203, 213, 225); // #CBD5E1
    private static final Color BORDE_SUAVE = new Color(226, 232, 240); // #E2E8F0
    private static final Color FONDO_SUAVE = new Color(248, 250, 252); // #F8FAFC
    private static final DateTimeFormatter FECHA_HORA_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private byte[] exportarPdf(Reporte reporte) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPdfVersion(PdfWriter.VERSION_1_4);
            doc.open();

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
            Paragraph pGen = new Paragraph("Generado: " + LocalDateTime.now().format(FECHA_HORA_FMT), fLogoSub);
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

            Paragraph pie = new Paragraph("SIGOC Web · Reporte ejecutivo generado el "
                    + LocalDateTime.now().format(FECHA_HORA_FMT), fPie);
            pie.setAlignment(Element.ALIGN_RIGHT);
            doc.add(pie);

            doc.close();
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Error generando PDF del reporte", ex);
        }
    }

    private void escribirEntradaZip(ZipOutputStream zos, String nombre, String contenido) throws IOException {
        zos.putNextEntry(new ZipEntry(nombre));
        zos.write(contenido.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private String columnaExcel(int index) {
        StringBuilder sb = new StringBuilder();
        int n = index;
        while (n >= 0) {
            sb.insert(0, (char) ('A' + (n % 26)));
            n = (n / 26) - 1;
        }
        return sb.toString();
    }

    private String escaparXml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private String csv(String s) {
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
