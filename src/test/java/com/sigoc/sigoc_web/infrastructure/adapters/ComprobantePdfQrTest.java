package com.sigoc.sigoc_web.infrastructure.adapters;

import com.lowagie.text.pdf.PdfDictionary;
import com.lowagie.text.pdf.PdfName;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters.ComprobantePdfAdapter;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ComprobantePdfQrTest {

    private static Comprobante comprobante(String estado) {
        Comprobante c = new Comprobante();
        c.setSerieNumero("CV01-000001");
        c.setSubtotal(new BigDecimal("500.00"));
        c.setIgv(new BigDecimal("90.00"));
        c.setTotal(new BigDecimal("590.00"));
        c.setCodigoPago("codigo-de-prueba");
        c.setEstado(estado);
        return c;
    }

    @Test
    void elComprobantePorPagarLlevaQrYLaUrlCompleta() throws IOException {
        var pdf = new PdfReader(new ComprobantePdfAdapter("https://pagos.ejemplo.pe/")
                .generarPdf(comprobante("EMITIDO"), null, null, null));

        String texto = new PdfTextExtractor(pdf).getTextFromPage(1);
        assertTrue(texto.contains("ESCANEA PARA PAGAR"), texto);
        assertTrue(texto.replaceAll("\\s", "").contains("https://pagos.ejemplo.pe/pago/codigo-de-prueba"), texto);
        assertEquals(1, imagenes(pdf));
    }

    @Test
    void unComprobantePagadoNoInvitaAPagar() throws IOException {
        var pdf = new PdfReader(new ComprobantePdfAdapter("https://pagos.ejemplo.pe")
                .generarPdf(comprobante("PAGADO"), null, null, null));

        assertFalse(new PdfTextExtractor(pdf).getTextFromPage(1).contains("codigo-de-prueba"));
        assertEquals(0, imagenes(pdf));
    }

    @Test
    void sinOrigenPublicoMuestraLaRutaSinQr() throws IOException {
        var pdf = new PdfReader(new ComprobantePdfAdapter().generarPdf(comprobante("EMITIDO"), null, null, null));

        assertTrue(new PdfTextExtractor(pdf).getTextFromPage(1).contains("/pago/codigo-de-prueba"));
        assertEquals(0, imagenes(pdf));
    }

    private static int imagenes(PdfReader pdf) {
        PdfDictionary recursos = pdf.getPageN(1).getAsDict(PdfName.RESOURCES);
        PdfDictionary objetos = recursos.getAsDict(PdfName.XOBJECT);
        if (objetos == null) return 0;
        return (int) objetos.getKeys().stream()
                .filter(k -> PdfName.IMAGE.equals(((PdfDictionary) PdfReader.getPdfObject(objetos.get((PdfName) k)))
                        .getAsName(PdfName.SUBTYPE)))
                .count();
    }
}
