package com.sigoc.sigoc_web.modules.personal.domain.services;

import com.sigoc.sigoc_web.modules.personal.domain.models.DeteccionRostro;
import com.sigoc.sigoc_web.modules.personal.domain.models.PasoVida;
import com.sigoc.sigoc_web.modules.personal.domain.models.ResultadoPruebaVida;
import com.sigoc.sigoc_web.modules.personal.domain.models.RetoVida;
import com.sigoc.sigoc_web.modules.personal.domain.models.UmbralesBiometricos;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Prueba de vida por movimiento de cabeza, evaluada solo en el servidor. */
public class EvaluadorPruebaVida {

    static final double PUNTAJE_MINIMO = 0.8;
    static final double YAW_FRENTE_MAXIMO = 0.12;
    static final double YAW_GIRO_MINIMO = 0.18;
    static final double PITCH_VARIACION_MINIMA = 0.10;

    private final UmbralesBiometricos umbrales;

    public EvaluadorPruebaVida(UmbralesBiometricos umbrales) {
        this.umbrales = umbrales;
    }

    public ResultadoPruebaVida evaluar(RetoVida reto, List<List<DeteccionRostro>> fotogramasPorPaso, Instant ahora) {
        if (!reto.vigente(ahora)) {
            return ResultadoPruebaVida.fallida("El reto expiró. Inicia la marcación nuevamente.");
        }
        return evaluar(reto.pasos(), fotogramasPorPaso);
    }

    /** @param fotogramasPorPaso detecciones agrupadas en el mismo orden que {@code pasos} */
    public ResultadoPruebaVida evaluar(List<PasoVida> pasos, List<List<DeteccionRostro>> fotogramasPorPaso) {
        if (pasos == null || pasos.isEmpty() || pasos.getFirst() != PasoVida.FRENTE
                || fotogramasPorPaso == null || fotogramasPorPaso.size() != pasos.size()
                || fotogramasPorPaso.stream().anyMatch(f -> f == null || f.isEmpty())) {
            return ResultadoPruebaVida.fallida("Faltan capturas de la secuencia solicitada.");
        }

        List<DeteccionRostro> todas = new ArrayList<>();
        fotogramasPorPaso.forEach(todas::addAll);
        DeteccionRostro referencia = todas.getFirst();
        // Al girar o inclinar la cabeza, la misma persona se parece menos a su foto de frente:
        // esos fotogramas usan el umbral de "misma persona" de SFace en lugar del frontal.
        List<Double> minimos = new ArrayList<>();
        for (int i = 0; i < pasos.size(); i++) {
            double minimo = pasos.get(i) == PasoVida.FRENTE ? umbrales.consistenciaVida()
                    : Math.min(umbrales.consistenciaVida(), umbrales.dudoso());
            minimos.addAll(Collections.nCopies(fotogramasPorPaso.get(i).size(), minimo));
        }
        for (int i = 0; i < todas.size(); i++) {
            DeteccionRostro actual = todas.get(i);
            if (actual.puntaje() < PUNTAJE_MINIMO) {
                return ResultadoPruebaVida.fallida("Rostro poco nítido. Mejora la iluminación.");
            }
            if (referencia.embedding().similitudCoseno(actual.embedding()) < minimos.get(i)) {
                return ResultadoPruebaVida.fallida(
                        "No pudimos confirmar que sea la misma persona. Gira la cabeza solo un poco y no te alejes de la cámara.");
            }
            for (int j = 0; j < i; j++) {
                if (actual.mismosPuntos(todas.get(j))) {
                    return ResultadoPruebaVida.fallida("Se detectó una imagen estática repetida.");
                }
            }
        }

        double pitchBase = fotogramasPorPaso.getFirst().stream()
                .mapToDouble(DeteccionRostro::pitch).average().orElseThrow();
        for (int i = 0; i < pasos.size(); i++) {
            PasoVida paso = pasos.get(i);
            if (fotogramasPorPaso.get(i).stream().noneMatch(d -> cumple(paso, d, pitchBase))) {
                return ResultadoPruebaVida.fallida("No se completó el movimiento solicitado (paso " + (i + 1) + "): "
                        + indicacion(paso) + " y quédate así mientras diga «Mantén».");
            }
        }
        return ResultadoPruebaVida.aprobada();
    }

    private static String indicacion(PasoVida paso) {
        return switch (paso) {
            case FRENTE -> "mira de frente a la cámara";
            case GIRO_IZQUIERDA -> "gira la cabeza hacia tu izquierda";
            case GIRO_DERECHA -> "gira la cabeza hacia tu derecha";
            case INCLINAR_ARRIBA -> "levanta un poco el mentón";
        };
    }

    private boolean cumple(PasoVida paso, DeteccionRostro d, double pitchBase) {
        return switch (paso) {
            case FRENTE -> Math.abs(d.yaw()) <= YAW_FRENTE_MAXIMO;
            case GIRO_IZQUIERDA -> d.yaw() >= YAW_GIRO_MINIMO;
            case GIRO_DERECHA -> d.yaw() <= -YAW_GIRO_MINIMO;
            case INCLINAR_ARRIBA -> pitchBase - d.pitch() >= PITCH_VARIACION_MINIMA;
        };
    }
}
