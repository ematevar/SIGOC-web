package com.sigoc.sigoc_web.shared.kernel.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Escribe "Página X de Y" al pie derecho; el total se completa en una plantilla al cerrar el documento.
 * Guarda estado del documento: se usa una instancia por PDF.
 */
public final class NumeracionPaginas extends PdfPageEventHelper {

    private static final float TAMANO = 7.5f;

    private final Color color;
    private final float altura;
    private PdfTemplate total;
    private BaseFont fuente;

    public NumeracionPaginas(Color color, float altura) {
        this.color = color;
        this.altura = altura;
    }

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
        float ancho = fuente.getWidthPoint(texto, TAMANO);
        float x = doc.right() - ancho - 20;
        PdfContentByte lienzo = writer.getDirectContent();
        lienzo.beginText();
        lienzo.setFontAndSize(fuente, TAMANO);
        lienzo.setColorFill(color);
        lienzo.setTextMatrix(x, altura);
        lienzo.showText(texto);
        lienzo.endText();
        lienzo.addTemplate(total, x + ancho, altura);
    }

    @Override
    public void onCloseDocument(PdfWriter writer, Document doc) {
        total.beginText();
        total.setFontAndSize(fuente, TAMANO);
        total.setColorFill(color);
        total.showText(String.valueOf(writer.getPageNumber() - 1));
        total.endText();
    }
}
