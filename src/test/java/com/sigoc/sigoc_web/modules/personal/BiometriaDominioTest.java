package com.sigoc.sigoc_web.modules.personal;

import com.sigoc.sigoc_web.modules.personal.domain.models.*;
import com.sigoc.sigoc_web.modules.personal.domain.services.EvaluadorPruebaVida;
import com.sigoc.sigoc_web.modules.personal.domain.services.IdentificadorFacial;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static com.sigoc.sigoc_web.modules.personal.domain.models.ClasificacionCoincidencia.*;
import static com.sigoc.sigoc_web.modules.personal.domain.models.PasoVida.*;
import static org.junit.jupiter.api.Assertions.*;

class BiometriaDominioTest {

    private final UmbralesBiometricos umbrales = UmbralesBiometricos.porDefecto();
    private final EvaluadorPruebaVida evaluador = new EvaluadorPruebaVida(umbrales);
    private final IdentificadorFacial identificador = new IdentificadorFacial(umbrales);
    private final Instant ahora = Instant.parse("2026-10-15T12:00:00Z");

    /** Vector unitario cuya similitud coseno con {@code eje(0)} es exactamente {@code s}. */
    private static EmbeddingFacial similar(double s, int otroEje) {
        float[] v = new float[EmbeddingFacial.DIMENSION];
        v[0] = (float) s;
        v[otroEje] = (float) Math.sqrt(1 - s * s);
        return new EmbeddingFacial(v);
    }

    private static EmbeddingFacial eje(int i) {
        float[] v = new float[EmbeddingFacial.DIMENSION];
        v[i] = 3f;
        return new EmbeddingFacial(v);
    }

    /** Ojos en x=40 y x=60 (distancia 20), y=40; boca en y=70. */
    private static DeteccionRostro rostro(double narizX, double narizY, EmbeddingFacial e) {
        return new DeteccionRostro(new PuntoFacial(40, 40), new PuntoFacial(60, 40), new PuntoFacial(narizX, narizY),
                new PuntoFacial(43, 70), new PuntoFacial(57, 70), 0.95, e);
    }

    private static List<DeteccionRostro> toma(double narizX, double narizY) {
        return List.of(rostro(narizX, narizY, eje(0)));
    }

    private RetoVida reto(PasoVida... pasos) {
        return new RetoVida("r1", List.of(pasos), 3, ahora.plusSeconds(45));
    }

    @Test void embeddingSeNormalizaYRechazaVectoresInvalidos() {
        assertEquals(1.0, eje(0).similitudCoseno(eje(0)), 1e-6);
        assertEquals(0.0, eje(0).similitudCoseno(eje(1)), 1e-6);
        assertEquals(eje(0), EmbeddingFacial.promedio(List.of(eje(0), eje(0))));
        assertThrows(IllegalArgumentException.class, () -> new EmbeddingFacial(new float[128]));
        assertThrows(IllegalArgumentException.class, () -> new EmbeddingFacial(new float[5]));
        assertFalse(eje(0).toString().contains("0.0"));
    }

    @Test void umbralesClasificanEnLosBordes() {
        assertEquals(ACEPTADO, umbrales.clasificar(0.45));
        assertEquals(DUDOSO, umbrales.clasificar(0.363));
        assertEquals(RECHAZADO, umbrales.clasificar(0.36));
        assertThrows(IllegalArgumentException.class, () -> new UmbralesBiometricos(0.3, 0.4, 0.6, 0.05));
    }

    @Test void poseSeDerivaDeLosPuntos() {
        assertEquals(0, rostro(50, 55, eje(0)).yaw(), 1e-9);
        assertEquals(0.4, rostro(58, 55, eje(0)).yaw(), 1e-9);
        assertEquals(0.5, rostro(50, 55, eje(0)).pitch(), 1e-9);
    }

    @Test void pruebaDeVidaAceptaLaSecuenciaPedida() {
        var r = evaluador.evaluar(reto(FRENTE, GIRO_DERECHA, GIRO_IZQUIERDA, INCLINAR_ARRIBA),
                List.of(toma(50, 55), toma(43, 55), toma(57, 55), toma(50, 50)), ahora);
        assertTrue(r.superada(), r.motivo());
    }

    @Test void pruebaDeVidaRechazaFraudesYErrores() {
        var reto = reto(FRENTE, GIRO_DERECHA);
        var buena = List.of(toma(50, 55), toma(43, 55));
        assertFalse(evaluador.evaluar(reto, buena, ahora.plusSeconds(45)).superada(), "expirado");
        assertFalse(evaluador.evaluar(reto, List.of(toma(50, 55)), ahora).superada(), "faltan pasos");
        assertFalse(evaluador.evaluar(reto, List.of(toma(50, 55), toma(57, 55)), ahora).superada(), "giro contrario");
        assertFalse(evaluador.evaluar(reto, List.of(toma(50, 55), toma(50, 55)), ahora).superada(), "foto repetida");
        assertFalse(evaluador.evaluar(reto, List.of(toma(50, 55), List.of(rostro(43, 55, eje(1)))), ahora).superada(),
                "otra persona");
    }

    @Test void pruebaDeVidaToleraElCambioDeAparienciaAlGirarPeroNoDeFrente() {
        var reto = reto(FRENTE, GIRO_DERECHA);
        // Parecido 0.45: normal para la misma cara girada, insuficiente entre dos fotos de frente.
        var girada = List.of(rostro(43, 55, similar(0.45, 1)));
        assertTrue(evaluador.evaluar(reto, List.of(toma(50, 55), girada), ahora).superada());
        var frenteDistinta = List.of(toma(50, 55).getFirst(), rostro(51, 55, similar(0.45, 1)));
        assertFalse(evaluador.evaluar(reto, List.of(frenteDistinta, List.of(rostro(43, 55, eje(0)))), ahora).superada());
        assertFalse(evaluador.evaluar(reto, List.of(toma(50, 55), List.of(rostro(43, 55, similar(0.30, 1)))), ahora).superada(),
                "otra persona girada");
    }

    @Test void retoExigeEmpezarDeFrente() {
        assertThrows(IllegalArgumentException.class, () -> reto(GIRO_DERECHA, FRENTE));
        assertThrows(IllegalArgumentException.class, () -> reto(FRENTE));
    }

    private static PlantillaFacial plantilla(int empleado, EmbeddingFacial e) {
        return new PlantillaFacial(empleado, empleado, e, "PRUEBA", 0.9, LocalDateTime.of(2026, 10, 1, 8, 0), true);
    }

    @Test void identificaElMejorCandidatoYMarcaAmbiguedad() {
        assertTrue(identificador.identificar(eje(0), List.of()).isEmpty());

        var claro = identificador.identificar(eje(0),
                List.of(plantilla(1, similar(0.30, 1)), plantilla(2, similar(0.90, 2)))).orElseThrow();
        assertEquals(2, claro.idEmpleado());
        assertEquals(ACEPTADO, claro.clasificacion());

        for (var orden : List.of(List.of(0.90, 0.88), List.of(0.88, 0.90))) {
            var ambiguo = identificador.identificar(eje(0),
                    List.of(plantilla(1, similar(orden.get(0), 1)), plantilla(2, similar(orden.get(1), 2)))).orElseThrow();
            assertEquals(DUDOSO, ambiguo.clasificacion());
        }
    }

    @Test void verificaUnoAUno() {
        var plantillas = List.of(plantilla(1, similar(0.40, 1)), plantilla(2, similar(0.90, 2)));
        assertEquals(DUDOSO, identificador.verificar(eje(0), 1, plantillas).orElseThrow().clasificacion());
        assertTrue(identificador.verificar(eje(0), 9, plantillas).isEmpty());
    }

    @Test void asistenciaManualConservaValoresCompatibles() {
        var sinSalida = new Asistencia(null, 1, 1, null, LocalTime.of(8, 0), null, "PRESENTE", true, null);
        assertEquals(MetodoMarcacion.MANUAL, sinSalida.getMetodoEntrada());
        assertNull(sinSalida.getMetodoSalida());
        assertNull(sinSalida.getConfianzaEntrada());
        var conSalida = new Asistencia(null, 1, 1, null, LocalTime.of(8, 0), LocalTime.of(17, 0), "PRESENTE", true, null);
        assertEquals(MetodoMarcacion.MANUAL, conSalida.getMetodoSalida());
    }
}
