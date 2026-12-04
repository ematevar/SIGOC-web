package com.sigoc.sigoc_web.modules.personal.domain.models;

public record ResultadoPruebaVida(boolean superada, String motivo) {

    public static ResultadoPruebaVida aprobada() {
        return new ResultadoPruebaVida(true, null);
    }

    public static ResultadoPruebaVida fallida(String motivo) {
        return new ResultadoPruebaVida(false, motivo);
    }
}
