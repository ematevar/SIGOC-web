package com.sigoc.sigoc_web.modules.personal;

import com.sigoc.sigoc_web.modules.personal.infrastructure.adapters.MotorFacialOpenCvAdapter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Solo corre si los modelos fueron descargados con scripts/descargar-modelos-faciales. */
@EnabledIf("modelosPresentes")
class MotorFacialOpenCvAdapterTest {

    private static final Path MODELOS = Path.of("models", "face");

    static boolean modelosPresentes() {
        return Files.isRegularFile(MODELOS.resolve(MotorFacialOpenCvAdapter.MODELO_DETECTOR))
                && Files.isRegularFile(MODELOS.resolve(MotorFacialOpenCvAdapter.MODELO_RECONOCEDOR));
    }

    private static byte[] lienzoVacio() throws IOException {
        var salida = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(320, 320, BufferedImage.TYPE_INT_RGB), "jpg", salida);
        return salida.toByteArray();
    }

    @Test void cargaLibreriaYModelosSinVerRostrosEnUnLienzoVacio() throws IOException {
        var motor = new MotorFacialOpenCvAdapter(MODELOS);
        assertTrue(motor.disponible());
        assertTrue(motor.analizar(lienzoVacio()).isEmpty());
        assertTrue(motor.analizar(new byte[]{1, 2, 3}).isEmpty());
        assertTrue(motor.disponible(), "la librería nativa debe haber cargado");
    }
}
