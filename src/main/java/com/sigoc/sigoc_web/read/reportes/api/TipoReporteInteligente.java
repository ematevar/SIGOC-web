package com.sigoc.sigoc_web.read.reportes.api;

import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;

/** Los 5 reportes inteligentes. */
public enum TipoReporteInteligente {
    RIESGO_ATRASO,
    ABASTECIMIENTO,
    ANOMALIAS,
    FLUJO_CAJA,
    PERSONAL;

    public static TipoReporteInteligente desdeParametro(String valor) {
        for (TipoReporteInteligente tipo : values()) {
            if (tipo.name().equalsIgnoreCase(valor == null ? "" : valor.trim())) {
                return tipo;
            }
        }
        throw new ReglaNegocioException("Tipo de reporte inteligente desconocido.");
    }
}
