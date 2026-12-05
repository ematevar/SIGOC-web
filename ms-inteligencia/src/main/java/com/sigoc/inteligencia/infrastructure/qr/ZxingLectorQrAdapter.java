package com.sigoc.inteligencia.infrastructure.qr;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.sigoc.inteligencia.application.port.out.LectorQrPort;
import com.sigoc.inteligencia.domain.model.Documento;
import com.sigoc.inteligencia.domain.model.TipoDocumento;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;

/**
 * Lee el QR de la foto con ZXing, dentro del propio servicio (no sale a internet).
 * Solo JPG y PNG: Java no abre WEBP sin librerías extra y un PDF habría que dibujarlo primero.
 * El QR es un extra: cualquier problema se trata como "no hay QR" y la lectura con IA sigue igual.
 */
public final class ZxingLectorQrAdapter implements LectorQrPort {

    /** Evita que una imagen enorme (o maliciosa) agote la memoria al descomprimirla. */
    private static final long MAX_PIXELES = 50_000_000L;
    /** En fotos de celular grandes el QR se encuentra mejor reduciendo la imagen. */
    private static final int LADO_REDUCIDO = 1600;
    private static final Map<DecodeHintType, Object> PISTAS = Map.of(
            DecodeHintType.TRY_HARDER, Boolean.TRUE,
            DecodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());

    @Override
    public Optional<String> leerTexto(Documento documento) {
        if (documento.tipo() != TipoDocumento.JPEG && documento.tipo() != TipoDocumento.PNG) {
            return Optional.empty();
        }
        try {
            BufferedImage imagen = abrir(documento.contenido());
            if (imagen == null) {
                return Optional.empty();
            }
            Optional<String> texto = decodificar(imagen);
            if (texto.isEmpty() && Math.max(imagen.getWidth(), imagen.getHeight()) > LADO_REDUCIDO) {
                texto = decodificar(reducir(imagen));
            }
            return texto;
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    private static BufferedImage abrir(byte[] bytes) throws IOException {
        try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) {
                return null;
            }
            ImageReader lector = lectores.next();
            try {
                lector.setInput(entrada, true, true);
                if ((long) lector.getWidth(0) * lector.getHeight(0) > MAX_PIXELES) {
                    return null;
                }
                return lector.read(0);
            } finally {
                lector.dispose();
            }
        }
    }

    private static Optional<String> decodificar(BufferedImage imagen) {
        int ancho = imagen.getWidth();
        int alto = imagen.getHeight();
        int[] pixeles = imagen.getRGB(0, 0, ancho, alto, null, 0, ancho);
        LuminanceSource fuente = new RGBLuminanceSource(ancho, alto, pixeles);
        for (BinaryBitmap mapa : new BinaryBitmap[]{
                new BinaryBitmap(new HybridBinarizer(fuente)),
                new BinaryBitmap(new GlobalHistogramBinarizer(fuente))}) {
            try {
                return Optional.of(new QRCodeReader().decode(mapa, PISTAS).getText());
            } catch (ReaderException e) {
                // probar con el siguiente método de binarización
            }
        }
        return Optional.empty();
    }

    private static BufferedImage reducir(BufferedImage original) {
        double escala = (double) LADO_REDUCIDO / Math.max(original.getWidth(), original.getHeight());
        int ancho = Math.max(1, (int) Math.round(original.getWidth() * escala));
        int alto = Math.max(1, (int) Math.round(original.getHeight() * escala));
        BufferedImage reducida = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = reducida.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(original, 0, 0, ancho, alto, null);
        } finally {
            g.dispose();
        }
        return reducida;
    }
}
