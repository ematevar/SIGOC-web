package com.sigoc.inteligencia.infrastructure.qr;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.sigoc.inteligencia.domain.model.Documento;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class ZxingLectorQrAdapterTest {

    private static final String TEXTO = "20601234565|01|F001|000245|732.60|4802.60|2026-11-28|6|20131312955|";
    private static final long MAX = 8 * 1024 * 1024;
    private final ZxingLectorQrAdapter lector = new ZxingLectorQrAdapter();

    /** Dibuja una "factura" blanca con texto y el QR en una esquina, como en un comprobante real. */
    static BufferedImage facturaConQr(int ancho, int alto, int ladoQr) throws Exception {
        BitMatrix matriz = new QRCodeWriter().encode(TEXTO, BarcodeFormat.QR_CODE, ladoQr, ladoQr);
        BufferedImage img = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, ancho, alto);
        g.setColor(Color.BLACK);
        g.drawString("FACTURA ELECTRONICA F001-000245", 30, 40);
        g.dispose();
        int x0 = ancho - ladoQr - 30;
        int y0 = alto - ladoQr - 30;
        for (int y = 0; y < matriz.getHeight(); y++) {
            for (int x = 0; x < matriz.getWidth(); x++) {
                if (matriz.get(x, y)) img.setRGB(x0 + x, y0 + y, 0x000000);
            }
        }
        return img;
    }

    static byte[] comoArchivo(BufferedImage img, String formato) throws Exception {
        var salida = new ByteArrayOutputStream();
        ImageIO.write(img, formato, salida);
        return salida.toByteArray();
    }

    @Test
    void leeElQrDeUnaFotoPng() throws Exception {
        var doc = Documento.de(comoArchivo(facturaConQr(800, 1000, 220), "png"), MAX);

        assertThat(lector.leerTexto(doc)).contains(TEXTO);
    }

    @Test
    void leeElQrDeUnaFotoJpgGrandeComoLaDeUnCelular() throws Exception {
        var doc = Documento.de(comoArchivo(facturaConQr(3000, 4000, 600), "jpg"), MAX);

        assertThat(lector.leerTexto(doc)).contains(TEXTO);
    }

    @Test
    void sinQrDevuelveVacio() throws Exception {
        var img = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
        var doc = Documento.de(comoArchivo(img, "png"), MAX);

        assertThat(lector.leerTexto(doc)).isEmpty();
    }

    @Test
    void unaImagenDanadaNoRompeLaLectura() throws Exception {
        byte[] png = comoArchivo(facturaConQr(800, 1000, 220), "png");
        byte[] cortado = Arrays.copyOf(png, 200);

        assertThat(lector.leerTexto(Documento.de(cortado, MAX))).isEmpty();
    }

    @Test
    void losPdfNoSeRevisan() {
        var pdf = Documento.de("%PDF-1.7 contenido".getBytes(StandardCharsets.US_ASCII), MAX);

        assertThat(lector.leerTexto(pdf)).isEmpty();
    }
}
