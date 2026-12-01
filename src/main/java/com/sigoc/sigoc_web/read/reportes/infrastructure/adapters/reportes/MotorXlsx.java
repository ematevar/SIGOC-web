package com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.reportes;

import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.*;

/** Motor interno de XLSX; conserva el formato y sus reglas anteriores. */
public final class MotorXlsx {
    public byte[] exportar(Reporte reporte) {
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

}
