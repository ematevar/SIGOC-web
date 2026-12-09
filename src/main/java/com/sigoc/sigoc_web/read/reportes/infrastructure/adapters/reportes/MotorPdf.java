package com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.reportes;

import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Motor interno de PDF: cabecera ejecutiva SIGOC, tabla sin truncamiento, formato numerico,
 * semaforos de alerta, fila de totales y pie con fecha de generacion y numero de pagina.
 * El formato es solo de presentacion y se decide por el nombre de la columna.
 */
public final class MotorPdf {
    private static final Color NAVY = new Color(15, 23, 42);         // #0F172A
    private static final Color SLATE = new Color(71, 85, 105);       // #475569
    private static final Color SLATE_CLARO = new Color(203, 213, 225); // #CBD5E1
    private static final Color BORDE_SUAVE = new Color(226, 232, 240); // #E2E8F0
    private static final Color FONDO_SUAVE = new Color(248, 250, 252); // #F8FAFC
    private static final Color ROJO_FONDO = new Color(254, 226, 226); // #FEE2E2
    private static final Color ROJO_TEXTO = new Color(153, 27, 27);   // #991B1B
    private static final DateTimeFormatter FECHA_HORA_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String MARCA_ALERTA = " (!)";
    /** Solo importes y conteos sumables; cantidades con unidades distintas y porcentajes no se totalizan. */
    private static final Set<String> COLUMNAS_TOTALIZABLES = Set.of(
            "Ingresos (S/)", "Egresos Material (S/)", "Egresos Planilla (S/)", "Otros Egresos (S/)",
            "Total Egresos (S/)", "Utilidad / Saldo (S/)", "Valorizado (S/)", "Cobrado (S/)",
            "Saldo Pendiente (S/)", "Asistencias Válidas");

    public byte[] exportar(Reporte reporte) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPdfVersion(PdfWriter.VERSION_1_4);
            writer.setPageEvent(new NumeroPagina());
            doc.open();

            String generado = LocalDateTime.now().format(FECHA_HORA_FMT);

            Font fLogo = new Font(Font.HELVETICA, 14, Font.BOLD, Color.WHITE);
            Font fLogoSub = new Font(Font.HELVETICA, 8, Font.NORMAL, SLATE_CLARO);
            Font fRepTitulo = new Font(Font.HELVETICA, 11, Font.BOLD, Color.WHITE);
            Font fHead = new Font(Font.HELVETICA, 8, Font.BOLD, Color.WHITE);
            Font fCell = new Font(Font.HELVETICA, 8, Font.NORMAL, NAVY);
            Font fAlerta = new Font(Font.HELVETICA, 8, Font.BOLD, ROJO_TEXTO);
            Font fTotal = new Font(Font.HELVETICA, 8, Font.BOLD, NAVY);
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

            for (int i = 0; i < cols.size(); i++) {
                PdfPCell hc = new PdfPCell(new Phrase(cols.get(i), fHead));
                if (esNumerica(reporte, i)) {
                    hc.setHorizontalAlignment(Element.ALIGN_RIGHT);
                }
                hc.setBackgroundColor(NAVY);
                hc.setBorder(Rectangle.NO_BORDER);
                hc.setPaddingTop(7f);
                hc.setPaddingBottom(7f);
                hc.setPaddingLeft(6f);
                hc.setPaddingRight(6f);
                table.addCell(hc);
            }

            boolean par = false;
            boolean hayAlertas = false;
            for (List<Object> fila : reporte.filas()) {
                Color bg = par ? FONDO_SUAVE : Color.WHITE;
                for (int i = 0; i < nCols; i++) {
                    Object v = i < fila.size() ? fila.get(i) : "";
                    String col = i < cols.size() ? cols.get(i) : "";
                    boolean alerta = esAlerta(cols, fila, col, v);
                    hayAlertas |= alerta;
                    String txt = formatear(col, v) + (alerta ? MARCA_ALERTA : "");
                    PdfPCell cell = new PdfPCell(new Phrase(txt, alerta ? fAlerta : fCell));
                    cell.setBackgroundColor(alerta ? ROJO_FONDO : bg);
                    cell.setBorder(Rectangle.BOTTOM);
                    cell.setBorderColorBottom(BORDE_SUAVE);
                    cell.setBorderWidthBottom(0.5f);
                    cell.setPaddingTop(6f);
                    cell.setPaddingBottom(6f);
                    cell.setPaddingLeft(6f);
                    cell.setPaddingRight(6f);
                    if (esNumerica(reporte, i)) {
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

            if (!reporte.filas().isEmpty()) {
                List<Object> totales = calcularTotales(reporte);
                if (totales != null) {
                    for (int i = 0; i < nCols; i++) {
                        String col = i < cols.size() ? cols.get(i) : "";
                        Object v = totales.get(i);
                        boolean alerta = esAlerta(cols, totales, col, v);
                        hayAlertas |= alerta;
                        String txt = formatear(col, v) + (alerta ? MARCA_ALERTA : "");
                        PdfPCell cell = new PdfPCell(new Phrase(txt, alerta ? fAlerta : fTotal));
                        cell.setBackgroundColor(alerta ? ROJO_FONDO : BORDE_SUAVE);
                        cell.setBorder(Rectangle.TOP);
                        cell.setBorderColorTop(NAVY);
                        cell.setBorderWidthTop(1f);
                        cell.setPadding(6f);
                        if (esNumerica(reporte, i)) {
                            cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
                        }
                        table.addCell(cell);
                    }
                }
            }

            doc.add(table);

            if (hayAlertas) {
                doc.add(new Paragraph(leyendaAlertas(cols), fPie));
            }

            Paragraph pie = new Paragraph("SIGOC Web · Reporte ejecutivo generado el " + generado, fPie);
            pie.setAlignment(Element.ALIGN_RIGHT);
            doc.add(pie);

            doc.close();
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Error generando PDF del reporte", ex);
        }
    }

    private static boolean esNumerica(Reporte reporte, int i) {
        if (i >= reporte.columnas().size()) {
            return false;
        }
        String col = reporte.columnas().get(i);
        return col.contains("(S/)") || col.contains("(%)")
                || reporte.filas().stream().anyMatch(f -> i < f.size() && f.get(i) instanceof Number);
    }

    private static String formatear(String col, Object v) {
        if (v == null) {
            return "";
        }
        if (!(v instanceof Number n) || col.equals("DNI") || col.contains("N°")) {
            return v.toString();
        }
        BigDecimal valor = new BigDecimal(n.toString());
        boolean moneda = col.contains("(S/)");
        boolean entero = !moneda && (n instanceof Integer || n instanceof Long);
        DecimalFormat formato = new DecimalFormat(entero ? "#,##0" : "#,##0.00",
                DecimalFormatSymbols.getInstance(Locale.US));
        formato.setRoundingMode(RoundingMode.HALF_UP);
        if (!moneda) {
            // Las cantidades conservan sus decimales; no se redondean a dos.
            formato.setMaximumFractionDigits(Math.max(formato.getMaximumFractionDigits(), valor.scale()));
            return formato.format(valor);
        }
        valor = valor.setScale(2, RoundingMode.HALF_UP);
        return (valor.signum() < 0 ? "-S/ " : "S/ ") + formato.format(valor.abs());
    }

    private static boolean esAlerta(List<String> cols, List<Object> fila, String col, Object v) {
        if (!(v instanceof Number n)) {
            return false;
        }
        double valor = n.doubleValue();
        return switch (col) {
            // Mismo criterio que las alertas de stock de la aplicacion: stock <= minimo.
            case "Stock Actual" -> {
                int i = cols.indexOf("Stock Mínimo");
                yield i >= 0 && i < fila.size() && fila.get(i) instanceof Number minimo
                        && valor <= minimo.doubleValue();
            }
            case "Desviación Abs." -> valor > 0;
            case "Utilidad / Saldo (S/)" -> valor < 0;
            // En la Curva S una desviacion negativa es atraso; en consumo de materiales no es alerta.
            case "Desviación (%)" -> cols.contains("Avance Ejecutado (%)") && valor < 0;
            default -> false;
        };
    }

    private static String leyendaAlertas(List<String> cols) {
        List<String> criterios = new ArrayList<>();
        if (cols.contains("Stock Mínimo")) criterios.add("stock en el mínimo o por debajo");
        if (cols.contains("Desviación Abs.")) criterios.add("consumo sobre lo presupuestado");
        if (cols.contains("Utilidad / Saldo (S/)")) criterios.add("déficit");
        if (cols.contains("Avance Ejecutado (%)")) criterios.add("avance por debajo de lo planificado");
        return "(!) Alerta: " + String.join("; ", criterios) + ".";
    }

    /** Devuelve null cuando el reporte no tiene columnas sumables. */
    private static List<Object> calcularTotales(Reporte reporte) {
        List<String> cols = reporte.columnas();
        if (cols.stream().noneMatch(COLUMNAS_TOTALIZABLES::contains)) {
            return null;
        }
        List<Object> totales = new ArrayList<>();
        for (int i = 0; i < cols.size(); i++) {
            if (!COLUMNAS_TOTALIZABLES.contains(cols.get(i))) {
                totales.add(i == 0 ? "TOTAL" : null);
                continue;
            }
            BigDecimal suma = BigDecimal.ZERO;
            boolean enteros = true;
            for (List<Object> fila : reporte.filas()) {
                if (i < fila.size() && fila.get(i) instanceof Number n) {
                    suma = suma.add(new BigDecimal(n.toString()));
                    enteros &= n instanceof Integer || n instanceof Long;
                }
            }
            totales.add(enteros ? (Object) suma.longValueExact() : suma.setScale(2, RoundingMode.HALF_UP));
        }
        int rentabilidad = cols.indexOf("Rentabilidad (%)");
        int ingresos = cols.indexOf("Ingresos (S/)");
        int utilidad = cols.indexOf("Utilidad / Saldo (S/)");
        if (rentabilidad >= 0 && ingresos >= 0 && utilidad >= 0) {
            BigDecimal ing = new BigDecimal(totales.get(ingresos).toString());
            BigDecimal util = new BigDecimal(totales.get(utilidad).toString());
            totales.set(rentabilidad, ing.signum() > 0
                    ? util.multiply(BigDecimal.valueOf(100)).divide(ing, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2));
        }
        return totales;
    }

    /** Escribe "Pagina X de Y"; el total se completa en una plantilla al cerrar el documento. */
    private static final class NumeroPagina extends PdfPageEventHelper {
        private PdfTemplate total;
        private BaseFont fuente;

        @Override
        public void onOpenDocument(PdfWriter writer, Document doc) {
            try {
                fuente = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, false);
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
            total = writer.getDirectContent().createTemplate(30, 12);
        }

        @Override
        public void onEndPage(PdfWriter writer, Document doc) {
            String texto = "Página " + writer.getPageNumber() + " de ";
            float ancho = fuente.getWidthPoint(texto, 7.5f);
            float x = doc.right() - ancho - 20;
            PdfContentByte lienzo = writer.getDirectContent();
            lienzo.beginText();
            lienzo.setFontAndSize(fuente, 7.5f);
            lienzo.setColorFill(SLATE);
            lienzo.setTextMatrix(x, 14);
            lienzo.showText(texto);
            lienzo.endText();
            lienzo.addTemplate(total, x + ancho, 14);
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document doc) {
            total.beginText();
            total.setFontAndSize(fuente, 7.5f);
            total.setColorFill(SLATE);
            total.showText(String.valueOf(writer.getPageNumber() - 1));
            total.endText();
        }
    }
}
