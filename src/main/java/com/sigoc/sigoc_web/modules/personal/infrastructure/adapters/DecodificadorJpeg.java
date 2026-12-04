package com.sigoc.sigoc_web.modules.personal.infrastructure.adapters;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Optional;

/** Decodifica en memoria revisando antes las dimensiones, para no inflar imágenes desmesuradas. */
final class DecodificadorJpeg {

    static final int LADO_MAXIMO = 2000;

    private DecodificadorJpeg() {
    }

    static Optional<BufferedImage> decodificar(byte[] jpeg) {
        if (jpeg == null || jpeg.length == 0) {
            return Optional.empty();
        }
        try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(jpeg))) {
            Iterator<ImageReader> lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) {
                return Optional.empty();
            }
            ImageReader lector = lectores.next();
            try {
                lector.setInput(entrada);
                if (!"JPEG".equalsIgnoreCase(lector.getFormatName())
                        || lector.getWidth(0) > LADO_MAXIMO || lector.getHeight(0) > LADO_MAXIMO) {
                    return Optional.empty();
                }
                return Optional.ofNullable(lector.read(0));
            } finally {
                lector.dispose();
            }
        } catch (IOException | RuntimeException ex) {
            return Optional.empty();
        }
    }
}
