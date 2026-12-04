package com.sigoc.sigoc_web.fixtures;

import com.sigoc.sigoc_web.modules.personal.domain.models.PasoVida;
import com.sigoc.sigoc_web.modules.personal.infrastructure.adapters.MotorFacialSimuladoAdapter;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Imágenes JPEG sintéticas que entiende {@link MotorFacialSimuladoAdapter}. */
public final class RostroSintetico {

    private static final int LADO = 320;

    private RostroSintetico() {
    }

    /**
     * @param identidad número de 16 bits que representa a la persona
     * @param variacion desplazamiento horizontal para que dos tomas del mismo paso no sean idénticas
     */
    public static byte[] jpeg(int identidad, PasoVida paso, int variacion) {
        BufferedImage imagen = new BufferedImage(LADO, LADO, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = imagen.createGraphics();
        try {
            // Fondo y óvalo en gris neutro: sus bordes no se confunden con los colores de los puntos.
            g.setColor(new Color(200, 200, 200));
            g.fillRect(0, 0, LADO, LADO);
            g.setColor(new Color(150, 150, 150));
            g.fillOval(80, 40, 160, 220);
            int narizX = 160 + switch (paso) {
                case GIRO_IZQUIERDA -> 24;
                case GIRO_DERECHA -> -24;
                default -> 0;
            };
            int narizY = paso == PasoVida.INCLINAR_ARRIBA ? 148 : 165;
            punto(g, Color.RED, 130 + variacion, 120);
            punto(g, Color.GREEN, 190 + variacion, 120);
            punto(g, Color.BLUE, narizX + variacion, narizY);
            punto(g, Color.YELLOW, 135 + variacion, 210);
            punto(g, Color.MAGENTA, 185 + variacion, 210);
            int celda = LADO / MotorFacialSimuladoAdapter.BITS_IDENTIDAD;
            for (int bit = 0; bit < MotorFacialSimuladoAdapter.BITS_IDENTIDAD; bit++) {
                g.setColor((identidad & (1 << bit)) != 0 ? Color.BLACK : Color.WHITE);
                g.fillRect(bit * celda, LADO * 9 / 10, celda, LADO / 10);
            }
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            ImageIO.write(imagen, "jpg", salida);
            return salida.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static void punto(Graphics2D g, Color color, int x, int y) {
        g.setColor(color);
        g.fillOval(x - 8, y - 8, 16, 16);
    }
}
