package com.sigoc.inteligencia.infrastructure.gemini;

import java.util.regex.Pattern;

/** Configuración de Gemini leída del entorno (.env). La llave nunca se escribe en logs. */
public record GeminiProperties(String apiKey, String modelo, String baseUrl, int timeoutSegundos) {

    private static final Pattern MODELO_VALIDO = Pattern.compile("[a-z0-9][a-z0-9.\\-]{1,60}");

    public GeminiProperties {
        apiKey = apiKey == null ? "" : apiKey.trim();
        modelo = modelo == null || modelo.isBlank() ? "gemini-3.5-flash-lite" : modelo.trim();
        if (!MODELO_VALIDO.matcher(modelo).matches()) {
            throw new IllegalArgumentException("GEMINI_MODELO no es un nombre de modelo válido.");
        }
        baseUrl = baseUrl == null || baseUrl.isBlank() ? "https://generativelanguage.googleapis.com" : baseUrl.trim();
        timeoutSegundos = Math.max(5, Math.min(60, timeoutSegundos));
    }

    public boolean configurado() {
        return !apiKey.isBlank();
    }

    @Override
    public String toString() {
        return "GeminiProperties[modelo=" + modelo + ", baseUrl=" + baseUrl + ", apiKey=" + (configurado() ? "***" : "(vacía)") + "]";
    }
}
