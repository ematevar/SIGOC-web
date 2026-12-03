package com.sigoc.sigoc_web.infrastructure.adapters;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.ExportadorReporteAdapter;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.sigoc.sigoc_web.read.reportes.api.FormatoExportacion;
import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

/** Compara contenido estable; no congela timestamps o identificadores del PDF/ZIP. */
class ExportacionLineaBaseTest {
    private final ExportadorReporteAdapter adapter = new ExportadorReporteAdapter();
    private final Reporte reporte = new Reporte("Referencia", List.of("Concepto", "Monto"),
            List.of(List.of("RUC, \"Andes\"", new BigDecimal("12.30")), Arrays.asList("Línea\nNueva", null)));

    @Test
    void csvConservaBomEscapeSaltosNulosYEscala() {
        assertEquals("\uFEFF\"Concepto\",\"Monto\"\n\"RUC, \"\"Andes\"\"\",\"12.30\"\n\"Línea\nNueva\",\"\"\n",
                new String(adapter.exportar(reporte, FormatoExportacion.CSV), StandardCharsets.UTF_8));
    }

    @Test
    void xlsxConservaEntradasTiposNumericosYContenidoCompleto() throws Exception {
        Map<String, String> entries = new TreeMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(adapter.exportar(reporte, FormatoExportacion.XLSX)))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                entries.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        assertEquals(Set.of("[Content_Types].xml", "_rels/.rels", "xl/workbook.xml",
                "xl/_rels/workbook.xml.rels", "xl/worksheets/sheet1.xml"), entries.keySet());
        String sheet = entries.get("xl/worksheets/sheet1.xml");
        assertAll(() -> assertTrue(sheet.contains("<c r=\"B3\" t=\"n\"><v>12.30</v></c>")),
                () -> assertTrue(sheet.contains("RUC, &quot;Andes&quot;")),
                () -> assertTrue(sheet.contains("Línea\nNueva")),
                () -> assertTrue(sheet.contains("<row r=\"4\">")));
    }

    @Test
    void pdfContieneTodasLasFilasSinCompararMetadatosVariables() throws Exception {
        List<List<Object>> rows = new ArrayList<>();
        for (int i = 1; i <= 140; i++) rows.add(List.of("Fila " + i, i));
        byte[] pdf = adapter.exportar(new Reporte("Referencia extensa", List.of("Concepto", "Monto"), rows), FormatoExportacion.PDF);
        try (PdfReader reader = new PdfReader(pdf)) {
            assertTrue(reader.getNumberOfPages() > 1);
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder text = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) text.append(extractor.getTextFromPage(page));
            for (int i = 1; i <= 140; i++) assertTrue(text.toString().contains("Fila " + i), "Falta fila " + i);
        }
    }
}
