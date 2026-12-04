package com.sigoc.sigoc_web.modules.personal;

import com.sigoc.sigoc_web.bootstrap.BiometriaConfig;
import com.sigoc.sigoc_web.fixtures.RostroSintetico;
import com.sigoc.sigoc_web.modules.personal.domain.models.*;
import com.sigoc.sigoc_web.modules.personal.domain.services.EvaluadorPruebaVida;
import com.sigoc.sigoc_web.modules.personal.infrastructure.adapters.CifradorAesGcmAdapter;
import com.sigoc.sigoc_web.modules.personal.infrastructure.adapters.MotorFacialOpenCvAdapter;
import com.sigoc.sigoc_web.modules.personal.infrastructure.adapters.MotorFacialSimuladoAdapter;
import com.sigoc.sigoc_web.modules.personal.infrastructure.adapters.RetoVidaMemoriaAdapter;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

import static com.sigoc.sigoc_web.modules.personal.domain.models.PasoVida.*;
import static org.junit.jupiter.api.Assertions.*;

class BiometriaAdaptadoresTest {

    private final MotorFacialSimuladoAdapter motor = new MotorFacialSimuladoAdapter();

    private DeteccionRostro detectar(int identidad, PasoVida paso) {
        return motor.analizar(RostroSintetico.jpeg(identidad, paso, 0)).orElseThrow();
    }

    @Test void motorSimuladoReconoceIdentidadYPose() {
        assertTrue(detectar(1234, FRENTE).embedding().similitudCoseno(detectar(1234, GIRO_DERECHA).embedding()) > 0.99);
        assertTrue(detectar(1234, FRENTE).embedding().similitudCoseno(detectar(4321, FRENTE).embedding()) < 0.363);
        var vida = new EvaluadorPruebaVida(UmbralesBiometricos.porDefecto()).evaluar(
                List.of(FRENTE, GIRO_IZQUIERDA, GIRO_DERECHA, INCLINAR_ARRIBA),
                List.of(List.of(detectar(7, FRENTE)), List.of(detectar(7, GIRO_IZQUIERDA)),
                        List.of(detectar(7, GIRO_DERECHA)), List.of(detectar(7, INCLINAR_ARRIBA))));
        assertTrue(vida.superada(), vida.motivo());
        assertTrue(motor.analizar(new byte[]{1, 2, 3}).isEmpty());
    }

    @Test void cifradorRecuperaElVectorYRechazaAlteraciones() {
        var cifrador = new CifradorAesGcmAdapter("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        float[] vector = {0.5f, -0.25f, 1f};
        byte[] cifrado = cifrador.cifrar(vector);
        assertArrayEquals(vector, cifrador.descifrar(cifrado));
        assertFalse(Arrays.equals(cifrado, cifrador.cifrar(vector)), "cada cifrado usa un IV nuevo");
        cifrado[cifrado.length - 1] ^= 1;
        assertThrows(ServicioNoDisponibleException.class, () -> cifrador.descifrar(cifrado));
        assertThrows(ServicioNoDisponibleException.class, () -> new CifradorAesGcmAdapter("").cifrar(vector));
        assertThrows(IllegalStateException.class, () -> new CifradorAesGcmAdapter("AAAA"));
    }

    @Test void retoSeConsumeUnaSolaVezYExpira() {
        Instant ahora = Instant.parse("2026-10-15T12:00:00Z");
        var retos = new RetoVidaMemoriaAdapter(Clock.fixed(ahora, ZoneOffset.UTC));
        retos.guardar(new RetoVida("a", List.of(FRENTE, GIRO_DERECHA), 3, ahora.plusSeconds(45)));
        retos.guardar(new RetoVida("b", List.of(FRENTE, GIRO_DERECHA), 3, ahora));
        assertTrue(retos.consumir("a").isPresent());
        assertTrue(retos.consumir("a").isEmpty());
        assertTrue(retos.consumir("b").isEmpty());
    }

    @Test void perfilProdProhibeElMotorSimuladoYSinModelosNoHayMotor() {
        var prod = new MockEnvironment();
        for (String perfil : List.of("prod","seguro","local")) {
            prod.setActiveProfiles(perfil);
            assertThrows(IllegalStateException.class, () -> new BiometriaConfig().motorFacialSimulado(prod));
        }
        prod.setActiveProfiles("test");
        assertNotNull(new BiometriaConfig().motorFacialSimulado(prod));
        assertThrows(ServicioNoDisponibleException.class, () -> new CifradorAesGcmAdapter("").cifrar(new float[]{1}));

        var sinModelos = new MotorFacialOpenCvAdapter(Path.of("target", "sin-modelos"));
        assertFalse(sinModelos.disponible());
        assertThrows(ServicioNoDisponibleException.class,
                () -> sinModelos.analizar(RostroSintetico.jpeg(1, FRENTE, 0)));
    }
}
