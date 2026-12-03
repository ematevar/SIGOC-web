package com.sigoc.sigoc_web.modules.personal.domain.models;

/**
 * Umbrales de similitud coseno. El valor "dudoso" es el publicado por OpenCV para SFace;
 * los demás deben calibrarse con capturas reales de obra.
 *
 * @param margen diferencia mínima entre el primer y el segundo candidato para aceptar sin confirmar
 */
public record UmbralesBiometricos(double aceptar, double dudoso, double consistenciaVida, double margen) {

    public UmbralesBiometricos {
        if (!(dudoso > 0 && aceptar >= dudoso && aceptar <= 1
                && consistenciaVida > 0 && consistenciaVida <= 1 && margen >= 0 && margen < 1)) {
            throw new IllegalArgumentException("Umbrales biométricos inconsistentes.");
        }
    }

    public static UmbralesBiometricos porDefecto() {
        return new UmbralesBiometricos(0.45, 0.363, 0.60, 0.05);
    }

    public ClasificacionCoincidencia clasificar(double similitud) {
        if (similitud >= aceptar) {
            return ClasificacionCoincidencia.ACEPTADO;
        }
        return similitud >= dudoso ? ClasificacionCoincidencia.DUDOSO : ClasificacionCoincidencia.RECHAZADO;
    }
}
