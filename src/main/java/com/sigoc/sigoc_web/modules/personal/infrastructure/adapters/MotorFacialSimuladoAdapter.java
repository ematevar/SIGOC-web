package com.sigoc.sigoc_web.modules.personal.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.personal.domain.models.DeteccionRostro;
import com.sigoc.sigoc_web.modules.personal.domain.models.EmbeddingFacial;
import com.sigoc.sigoc_web.modules.personal.domain.models.PuntoFacial;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.MotorReconocimientoFacialPort;

import java.awt.image.BufferedImage;
import java.util.Optional;
import java.util.Random;
import java.util.function.IntPredicate;

/**
 * Motor determinista para pruebas y CI. Solo entiende imágenes sintéticas:
 * <ul>
 *   <li>cinco círculos de color puro como landmarks: ojo derecho rojo, ojo izquierdo verde,
 *       nariz azul, boca derecha amarilla y boca izquierda magenta;</li>
 *   <li>una banda en el 10 % inferior con {@value #BITS_IDENTIDAD} celdas negras (1) o blancas (0)
 *       que codifican la identidad, de la que se deriva un embedding reproducible.</li>
 * </ul>
 * Nunca debe usarse en producción: no reconoce rostros reales.
 */
public class MotorFacialSimuladoAdapter implements MotorReconocimientoFacialPort {

    public static final int BITS_IDENTIDAD = 16;
    private static final int PIXELES_MINIMOS = 6;
    private static final int EXTENSION_MAXIMA = 40;

    @Override
    public boolean disponible() {
        return true;
    }

    @Override
    public String modelo() {
        return "SIMULADO-1";
    }

    @Override
    public Optional<DeteccionRostro> analizar(byte[] imagenJpeg) {
        BufferedImage imagen = DecodificadorJpeg.decodificar(imagenJpeg).orElse(null);
        if (imagen == null || imagen.getWidth() < BITS_IDENTIDAD * 4 || imagen.getHeight() < 60) {
            return Optional.empty();
        }
        PuntoFacial ojoDerecho = centro(imagen, rgb -> alto(rgb, 16) && bajo(rgb, 8) && bajo(rgb, 0));
        PuntoFacial ojoIzquierdo = centro(imagen, rgb -> bajo(rgb, 16) && alto(rgb, 8) && bajo(rgb, 0));
        PuntoFacial nariz = centro(imagen, rgb -> bajo(rgb, 16) && bajo(rgb, 8) && alto(rgb, 0));
        PuntoFacial bocaDerecha = centro(imagen, rgb -> alto(rgb, 16) && alto(rgb, 8) && bajo(rgb, 0));
        PuntoFacial bocaIzquierda = centro(imagen, rgb -> alto(rgb, 16) && bajo(rgb, 8) && alto(rgb, 0));
        if (ojoDerecho == null || ojoIzquierdo == null || nariz == null
                || bocaDerecha == null || bocaIzquierda == null) {
            return Optional.empty();
        }
        return Optional.of(new DeteccionRostro(ojoDerecho, ojoIzquierdo, nariz, bocaDerecha, bocaIzquierda,
                0.95, embeddingDe(leerIdentidad(imagen))));
    }

    private static boolean alto(int rgb, int desplazamiento) {
        return ((rgb >> desplazamiento) & 0xFF) >= 180;
    }

    private static boolean bajo(int rgb, int desplazamiento) {
        return ((rgb >> desplazamiento) & 0xFF) <= 90;
    }

    /** Centroide del color; null si no aparece o si está repartido (más de un rostro). */
    private static PuntoFacial centro(BufferedImage imagen, IntPredicate color) {
        long sumaX = 0;
        long sumaY = 0;
        int total = 0;
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = -1;
        int maxY = -1;
        int limiteY = (int) (imagen.getHeight() * 0.9);
        for (int y = 0; y < limiteY; y++) {
            for (int x = 0; x < imagen.getWidth(); x++) {
                if (!color.test(imagen.getRGB(x, y))) {
                    continue;
                }
                sumaX += x;
                sumaY += y;
                total++;
                minX = Math.min(minX, x);
                minY = Math.min(minY, y);
                maxX = Math.max(maxX, x);
                maxY = Math.max(maxY, y);
            }
        }
        if (total < PIXELES_MINIMOS || maxX - minX > EXTENSION_MAXIMA || maxY - minY > EXTENSION_MAXIMA) {
            return null;
        }
        return new PuntoFacial((double) sumaX / total, (double) sumaY / total);
    }

    private static int leerIdentidad(BufferedImage imagen) {
        int identidad = 0;
        int y = (int) (imagen.getHeight() * 0.95);
        for (int bit = 0; bit < BITS_IDENTIDAD; bit++) {
            int x = (int) (imagen.getWidth() * (bit + 0.5) / BITS_IDENTIDAD);
            if (((imagen.getRGB(x, y) >> 8) & 0xFF) < 128) {
                identidad |= 1 << bit;
            }
        }
        return identidad;
    }

    /** Vectores pseudoaleatorios: identidades distintas quedan casi ortogonales. */
    private static EmbeddingFacial embeddingDe(int identidad) {
        Random generador = new Random(identidad * 0x9E3779B97F4A7C15L);
        float[] valores = new float[EmbeddingFacial.DIMENSION];
        for (int i = 0; i < valores.length; i++) {
            valores[i] = (float) generador.nextGaussian();
        }
        return new EmbeddingFacial(valores);
    }
}
