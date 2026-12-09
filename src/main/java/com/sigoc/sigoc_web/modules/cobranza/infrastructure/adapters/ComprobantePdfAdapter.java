package com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.lowagie.text.*;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;
import com.sigoc.sigoc_web.support.clientes.api.ClienteVista;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Valorizacion;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ExportadorComprobantePdfPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/**
 * Genera el comprobante interno de valorización CV01 en formato PDF usando OpenPDF (RF-19).
 */
@Component
public class ComprobantePdfAdapter implements ExportadorComprobantePdfPort {

    private static final DateTimeFormatter FECHA_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Color NAVY = new Color(15, 23, 42);         // #0F172A
    private static final Color AZUL_INST = new Color(29, 78, 216);   // #1D4ED8
    private static final Color SLATE = new Color(71, 85, 105);       // #475569
    private static final Color SLATE_CLARO = new Color(203, 213, 225); // #CBD5E1
    private static final Color BORDE_SUAVE = new Color(226, 232, 240); // #E2E8F0
    private static final Color FONDO_SUAVE = new Color(248, 250, 252); // #F8FAFC
    private static final Color AMBAR_FONDO = new Color(255, 251, 235); // #FFFBEB
    private static final Color AMBAR_BORDE = new Color(217, 119, 6);   // #D97706
    private static final Color AMBAR_TEXTO = new Color(120, 53, 15);   // #78350F

    /** Origen público de la aplicación, sin barra final. Vacío: el comprobante sale sin QR. */
    private final String origenPublico;

    public ComprobantePdfAdapter() {
        this("");
    }

    @Autowired
    public ComprobantePdfAdapter(@Value("${sigoc.web.base-url:}") String origenPublico) {
        this.origenPublico = origenPublico == null ? "" : origenPublico.strip().replaceAll("/+$", "");
    }

    @Override
    public byte[] generarPdf(Comprobante comp, Valorizacion val, ObraVista obra, ClienteVista cliente) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 32, 32);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            writer.setPageEvent(new NumeroPagina());
            doc.open();

            Font fLogo = new Font(Font.HELVETICA, 18, Font.BOLD, Color.WHITE);
            Font fLogoSub = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, SLATE_CLARO);
            Font fDocTipo = new Font(Font.HELVETICA, 8.5f, Font.BOLD, new Color(147, 197, 253));
            Font fDocNum = new Font(Font.HELVETICA, 13, Font.BOLD, Color.WHITE);
            Font fBadge = new Font(Font.HELVETICA, 8, Font.BOLD, Color.WHITE);
            Font fBanner = new Font(Font.HELVETICA, 8.5f, Font.BOLD, AMBAR_TEXTO);
            Font fEtiqueta = new Font(Font.HELVETICA, 8, Font.BOLD, SLATE);
            Font fTexto = new Font(Font.HELVETICA, 9.5f, Font.NORMAL, NAVY);
            Font fTextoBold = new Font(Font.HELVETICA, 9.5f, Font.BOLD, NAVY);
            Font fTablaHead = new Font(Font.HELVETICA, 9, Font.BOLD, Color.WHITE);
            Font fTotalLabel = new Font(Font.HELVETICA, 10, Font.BOLD, Color.WHITE);
            Font fTotalVal = new Font(Font.HELVETICA, 11, Font.BOLD, Color.WHITE);
            Font fPagoTitulo = new Font(Font.HELVETICA, 8.5f, Font.BOLD, AZUL_INST);
            Font fFirma = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, SLATE);
            Font fPie = new Font(Font.HELVETICA, 7.5f, Font.NORMAL, SLATE);

            // 1. Encabezado superior corporativo
            PdfPTable headerTbl = new PdfPTable(new float[]{1.35f, 1.15f});
            headerTbl.setWidthPercentage(100);
            headerTbl.setSpacingAfter(12f);

            PdfPCell leftHeader = new PdfPCell();
            leftHeader.setBackgroundColor(NAVY);
            leftHeader.setBorder(Rectangle.NO_BORDER);
            leftHeader.setPaddingTop(14f);
            leftHeader.setPaddingBottom(14f);
            leftHeader.setPaddingLeft(16f);
            leftHeader.setPaddingRight(10f);
            leftHeader.setVerticalAlignment(Element.ALIGN_MIDDLE);
            Paragraph pLogo = new Paragraph("SIGOC", fLogo);
            pLogo.setSpacingAfter(2f);
            leftHeader.addElement(pLogo);
            leftHeader.addElement(new Paragraph("Sistema Integral de Gestión de Obras Civiles", fLogoSub));
            headerTbl.addCell(leftHeader);

            PdfPCell rightHeader = new PdfPCell();
            rightHeader.setBackgroundColor(NAVY);
            rightHeader.setBorder(Rectangle.NO_BORDER);
            rightHeader.setPaddingTop(14f);
            rightHeader.setPaddingBottom(14f);
            rightHeader.setPaddingLeft(10f);
            rightHeader.setPaddingRight(16f);
            rightHeader.setHorizontalAlignment(Element.ALIGN_RIGHT);
            rightHeader.setVerticalAlignment(Element.ALIGN_MIDDLE);

            Paragraph pTipo = new Paragraph("COMPROBANTE INTERNO DE VALORIZACIÓN", fDocTipo);
            pTipo.setAlignment(Element.ALIGN_RIGHT);
            pTipo.setSpacingAfter(3f);
            rightHeader.addElement(pTipo);

            Paragraph pNum = new Paragraph(comp.getSerieNumero() != null ? comp.getSerieNumero() : "-", fDocNum);
            pNum.setAlignment(Element.ALIGN_RIGHT);
            pNum.setSpacingAfter(5f);
            rightHeader.addElement(pNum);

            PdfPTable badgeWrap = new PdfPTable(1);
            badgeWrap.setWidthPercentage(48);
            badgeWrap.setHorizontalAlignment(Element.ALIGN_RIGHT);
            PdfPCell badgeCell = new PdfPCell(new Phrase(
                    "ESTADO: " + (comp.getEstado() != null ? comp.getEstado() : "-"), fBadge));
            badgeCell.setBackgroundColor(AZUL_INST);
            badgeCell.setBorder(Rectangle.NO_BORDER);
            badgeCell.setPaddingTop(3f);
            badgeCell.setPaddingBottom(3f);
            badgeCell.setPaddingLeft(8f);
            badgeCell.setPaddingRight(8f);
            badgeCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            badgeWrap.addCell(badgeCell);
            rightHeader.addElement(badgeWrap);

            headerTbl.addCell(rightHeader);
            doc.add(headerTbl);

            // 2. Franja de aviso legal
            PdfPTable bannerTbl = new PdfPTable(1);
            bannerTbl.setWidthPercentage(100);
            bannerTbl.setSpacingAfter(12f);
            PdfPCell bannerCell = new PdfPCell(new Phrase(
                    "DOCUMENTO INTERNO DE COBRANZA Y CONTROL PRESUPUESTAL — SIN VALOR TRIBUTARIO SUNAT", fBanner));
            bannerCell.setBackgroundColor(AMBAR_FONDO);
            bannerCell.setBorder(Rectangle.LEFT);
            bannerCell.setBorderWidthLeft(3f);
            bannerCell.setBorderColorLeft(AMBAR_BORDE);
            bannerCell.setPaddingTop(8f);
            bannerCell.setPaddingBottom(8f);
            bannerCell.setPaddingLeft(10f);
            bannerCell.setPaddingRight(10f);
            bannerTbl.addCell(bannerCell);
            doc.add(bannerTbl);

            // 3. Bloque de información de Obra y Cliente (tarjeta 2 columnas)
            String nombreObra = obra != null ? obra.getNombre() : "Obra #" + (val != null ? val.getIdObra() : "-");
            // Se presenta el cliente actual; no se congela un snapshot legal del documento.
            String nombreCliente = cliente != null
                    ? cliente.getNombreRazonSocial() + " (" + cliente.getTipoDocumento() + " " + cliente.getNumeroDocumento() + ")"
                    : (obra != null && obra.getCliente() != null ? obra.getCliente() : "No especificado");
            String fechaEmision = comp.getFechaEmision() != null ? comp.getFechaEmision().format(FECHA_FMT) : "-";
            String vigencia = comp.getVenceEl() != null ? comp.getVenceEl().format(FECHA_HORA_FMT) : "72 horas";
            String numVal = val != null && val.getNumero() != null ? "N° " + val.getNumero() : "-";
            String periodo = val != null && val.getPeriodo() != null ? val.getPeriodo() : "-";

            PdfPTable infoCard = new PdfPTable(1);
            infoCard.setWidthPercentage(100);
            infoCard.setSpacingAfter(14f);

            PdfPCell cardCell = new PdfPCell();
            cardCell.setBackgroundColor(FONDO_SUAVE);
            cardCell.setBorderColor(BORDE_SUAVE);
            cardCell.setBorderWidth(0.75f);
            cardCell.setPadding(8f);

            PdfPTable infoCols = new PdfPTable(new float[]{1.15f, 0.85f});
            infoCols.setWidthPercentage(100);

            PdfPCell colIzq = new PdfPCell();
            colIzq.setBorder(Rectangle.NO_BORDER);
            colIzq.setPadding(2f);
            agregarCampoTarjeta(colIzq, "OBRA", nombreObra, fEtiqueta, fTextoBold);
            agregarCampoTarjeta(colIzq, "Cliente:", nombreCliente, fEtiqueta, fTexto);
            agregarCampoTarjeta(colIzq, "VALORIZACIÓN", numVal, fEtiqueta, fTexto);
            agregarCampoTarjeta(colIzq, "PERIODO", periodo, fEtiqueta, fTexto);
            infoCols.addCell(colIzq);

            PdfPCell colDer = new PdfPCell();
            colDer.setBorder(Rectangle.NO_BORDER);
            colDer.setPadding(2f);
            agregarCampoTarjeta(colDer, "COMPROBANTE", comp.getSerieNumero() != null ? comp.getSerieNumero() : "-", fEtiqueta, fTextoBold);
            agregarCampoTarjeta(colDer, "FECHA DE EMISIÓN", fechaEmision, fEtiqueta, fTexto);
            agregarCampoTarjeta(colDer, "ESTADO", comp.getEstado() != null ? comp.getEstado() : "-", fEtiqueta, fTexto);
            agregarCampoTarjeta(colDer, "VIGENCIA ENLACE", vigencia, fEtiqueta, fTexto);
            infoCols.addCell(colDer);

            cardCell.addElement(infoCols);
            infoCard.addCell(cardCell);
            doc.add(infoCard);

            // 4. Tabla de Concepto / Valorización
            PdfPTable detalle = new PdfPTable(new float[]{3.6f, 1.2f, 1.3f});
            detalle.setWidthPercentage(100);
            detalle.setSpacingAfter(14f);
            agregarCabecera(detalle, "Concepto", fTablaHead, Element.ALIGN_LEFT);
            agregarCabecera(detalle, "Avance %", fTablaHead, Element.ALIGN_RIGHT);
            agregarCabecera(detalle, "Importe (S/)", fTablaHead, Element.ALIGN_RIGHT);

            String descVal = "Valorización de obra N° " + (val != null && val.getNumero() != null ? val.getNumero() : 1)
                    + (val != null && val.getPeriodo() != null ? " — Periodo " + val.getPeriodo() : "")
                    + (val != null && val.getAvanceAcumulado() != null ? " (Acum. " + val.getAvanceAcumulado() + "%)" : "");
            PdfPCell cDesc = crearCeldaDetalle(descVal, fTexto, Element.ALIGN_LEFT);
            detalle.addCell(cDesc);

            String pctStr = val != null && val.getPorcentajeAvancePeriodo() != null
                    ? val.getPorcentajeAvancePeriodo() + " %" : "-";
            detalle.addCell(crearCeldaDetalle(pctStr, fTexto, Element.ALIGN_RIGHT));
            detalle.addCell(crearCeldaDetalle(soles(comp.getSubtotal()), fTextoBold, Element.ALIGN_RIGHT));

            doc.add(detalle);

            // 5. Resumen de Totales
            PdfPTable totales = new PdfPTable(new float[]{1.4f, 1.1f});
            totales.setWidthPercentage(48);
            totales.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totales.setSpacingAfter(18f);
            agregarFilaTotal(totales, "Subtotal valorizado", soles(comp.getSubtotal()), fEtiqueta, fTexto, false);
            agregarFilaTotal(totales, "IGV (18%)", soles(comp.getIgv()), fEtiqueta, fTexto, false);
            agregarFilaTotal(totales, "TOTAL A PAGAR", soles(comp.getTotal()), fTotalLabel, fTotalVal, true);
            doc.add(totales);

            // 6. Sección inferior de Pago y Conformidad
            if (comp.getCodigoPago() != null && !comp.getCodigoPago().isBlank()
                    && !"PAGADO".equalsIgnoreCase(comp.getEstado())) {
                doc.add(cajaDePago(comp.getCodigoPago(), vigencia, fPagoTitulo, fTexto, fPie));
            }

            PdfPTable firmas = new PdfPTable(new float[]{1f, 0.25f, 1f});
            firmas.setWidthPercentage(100);
            firmas.setSpacingBefore(10f);
            firmas.setSpacingAfter(18f);

            firmas.addCell(crearCeldaFirma("Emitido por: Administración / Contabilidad SIGOC", fFirma));
            PdfPCell sep = new PdfPCell(new Phrase(""));
            sep.setBorder(Rectangle.NO_BORDER);
            firmas.addCell(sep);
            firmas.addCell(crearCeldaFirma("Conformidad del Cliente / Supervisión", fFirma));
            doc.add(firmas);

            PdfPTable pieTbl = new PdfPTable(1);
            pieTbl.setWidthPercentage(100);
            PdfPCell pieCell = new PdfPCell(new Phrase(
                    "Documento generado el " + LocalDateTime.now().format(FECHA_HORA_FMT)
                            + " · Trazabilidad SIGOC Web · Comprobante "
                            + (comp.getSerieNumero() != null ? comp.getSerieNumero() : "-"),
                    fPie));
            pieCell.setBorder(Rectangle.TOP);
            pieCell.setBorderColorTop(BORDE_SUAVE);
            pieCell.setBorderWidthTop(0.75f);
            pieCell.setPaddingTop(6f);
            pieCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            pieTbl.addCell(pieCell);
            doc.add(pieTbl);

            doc.close();
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Enlace público de pago, con un QR para abrirlo desde el celular. */
    private PdfPTable cajaDePago(String codigoPago, String vigencia, Font fTitulo, Font fTexto, Font fNota) {
        boolean conQr = !origenPublico.isEmpty();
        String url = origenPublico + "/pago/" + codigoPago;

        PdfPTable caja = new PdfPTable(conQr ? new float[]{1f, 3.8f} : new float[]{1f});
        caja.setWidthPercentage(100);
        caja.setSpacingAfter(24f);
        caja.setKeepTogether(true);

        if (conQr) {
            Image qr = codigoQr(url);
            qr.scaleAbsolute(96f, 96f);
            PdfPCell celdaQr = new PdfPCell(qr, false);
            celdaQr.setBackgroundColor(Color.WHITE);
            celdaQr.setBorderColor(SLATE_CLARO);
            celdaQr.setBorderWidth(0.75f);
            celdaQr.setPadding(8f);
            celdaQr.setHorizontalAlignment(Element.ALIGN_CENTER);
            celdaQr.setVerticalAlignment(Element.ALIGN_MIDDLE);
            caja.addCell(celdaQr);
        }

        PdfPCell texto = new PdfPCell();
        texto.setBackgroundColor(FONDO_SUAVE);
        texto.setBorderColor(SLATE_CLARO);
        texto.setBorderWidth(0.75f);
        texto.setPadding(10f);
        texto.setVerticalAlignment(Element.ALIGN_MIDDLE);
        Paragraph titulo = new Paragraph(conQr ? "ESCANEA PARA PAGAR EN LÍNEA" : "ENLACE PÚBLICO DE PAGO", fTitulo);
        titulo.setSpacingAfter(4f);
        texto.addElement(titulo);
        Chunk enlace = new Chunk(url, fTexto);
        if (conQr) {
            enlace.setAnchor(url);
        }
        Paragraph direccion = new Paragraph("URL de pago: ", fTexto);
        direccion.add(enlace);
        texto.addElement(direccion);
        texto.addElement(new Paragraph("Vence: " + vigencia + " · Si el enlace venció, solicita su renovación a Contabilidad.", fNota));
        caja.addCell(texto);
        return caja;
    }

    private Image codigoQr(String contenido) {
        try {
            BitMatrix modulos = new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, 0, 0,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 2));
            // Cada módulo ocupa 8 píxeles para que los bordes sigan nítidos al ampliar o imprimir.
            int escala = 8;
            BufferedImage imagen = new BufferedImage(modulos.getWidth() * escala, modulos.getHeight() * escala,
                    BufferedImage.TYPE_BYTE_BINARY);
            for (int x = 0; x < imagen.getWidth(); x++) {
                for (int y = 0; y < imagen.getHeight(); y++) {
                    imagen.setRGB(x, y, (modulos.get(x / escala, y / escala) ? Color.BLACK : Color.WHITE).getRGB());
                }
            }
            return Image.getInstance(imagen, null, true);
        } catch (WriterException | IOException | BadElementException ex) {
            throw new IllegalStateException("No se pudo generar el código QR de pago.", ex);
        }
    }

    private void agregarCampoTarjeta(PdfPCell contenedor, String etiqueta, String valor, Font fEtiq, Font fVal) {
        Paragraph p = new Paragraph();
        p.setSpacingAfter(5f);
        p.add(new Chunk(etiqueta + "\n", fEtiq));
        p.add(new Chunk(valor != null ? valor : "-", fVal));
        contenedor.addElement(p);
    }

    private void agregarCabecera(PdfPTable t, String texto, Font f, int alineacion) {
        PdfPCell c = new PdfPCell(new Phrase(texto, f));
        c.setBackgroundColor(NAVY);
        c.setBorder(Rectangle.NO_BORDER);
        c.setHorizontalAlignment(alineacion);
        c.setPaddingTop(9f);
        c.setPaddingBottom(9f);
        c.setPaddingLeft(10f);
        c.setPaddingRight(10f);
        t.addCell(c);
    }

    private PdfPCell crearCeldaDetalle(String texto, Font f, int alineacion) {
        PdfPCell c = new PdfPCell(new Phrase(texto, f));
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColorBottom(BORDE_SUAVE);
        c.setBorderWidthBottom(0.75f);
        c.setHorizontalAlignment(alineacion);
        c.setPaddingTop(10f);
        c.setPaddingBottom(10f);
        c.setPaddingLeft(10f);
        c.setPaddingRight(10f);
        return c;
    }

    private void agregarFilaTotal(PdfPTable t, String k, String v, Font fk, Font fv, boolean destacado) {
        PdfPCell ck = new PdfPCell(new Phrase(k, fk));
        PdfPCell cv = new PdfPCell(new Phrase(v, fv));
        cv.setHorizontalAlignment(Element.ALIGN_RIGHT);
        if (destacado) {
            ck.setBackgroundColor(NAVY);
            cv.setBackgroundColor(NAVY);
            ck.setBorder(Rectangle.NO_BORDER);
            cv.setBorder(Rectangle.NO_BORDER);
            ck.setPaddingTop(9f);
            ck.setPaddingBottom(9f);
            cv.setPaddingTop(9f);
            cv.setPaddingBottom(9f);
        } else {
            ck.setBorder(Rectangle.BOTTOM);
            cv.setBorder(Rectangle.BOTTOM);
            ck.setBorderColorBottom(BORDE_SUAVE);
            cv.setBorderColorBottom(BORDE_SUAVE);
            ck.setBorderWidthBottom(0.5f);
            cv.setBorderWidthBottom(0.5f);
            ck.setPaddingTop(7f);
            ck.setPaddingBottom(7f);
            cv.setPaddingTop(7f);
            cv.setPaddingBottom(7f);
        }
        ck.setPaddingLeft(10f);
        ck.setPaddingRight(8f);
        cv.setPaddingLeft(8f);
        cv.setPaddingRight(10f);
        t.addCell(ck);
        t.addCell(cv);
    }

    private PdfPCell crearCeldaFirma(String texto, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(texto, f));
        c.setBorder(Rectangle.TOP);
        c.setBorderColorTop(SLATE_CLARO);
        c.setBorderWidthTop(0.75f);
        c.setPaddingTop(6f);
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        return c;
    }

    private String soles(BigDecimal n) {
        BigDecimal valor = n == null ? BigDecimal.ZERO : n;
        return (valor.signum() < 0 ? "-S/ " : "S/ ") + String.format(Locale.US, "%,.2f", valor.abs());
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
            lienzo.setTextMatrix(x, 16);
            lienzo.showText(texto);
            lienzo.endText();
            lienzo.addTemplate(total, x + ancho, 16);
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
