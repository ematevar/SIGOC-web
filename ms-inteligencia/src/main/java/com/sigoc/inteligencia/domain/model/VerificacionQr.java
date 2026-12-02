package com.sigoc.inteligencia.domain.model;

/** Resultado de comparar lo que leyó la IA con el QR impreso en el comprobante electrónico. */
public enum VerificacionQr {
    /** No se encontró un QR de SUNAT (comprobante de papel, foto sin QR, PDF o WEBP). */
    SIN_QR,
    /** RUC, serie, número, fecha, IGV y total de la IA coinciden con el QR. */
    COINCIDE,
    /** Algún dato no coincide o la IA no lo leyó; el detalle va en las advertencias. */
    NO_COINCIDE
}
