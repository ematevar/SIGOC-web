package com.sigoc.inteligencia.domain.model;

/** Formatos aceptados, reconocidos por su firma binaria. */
public enum TipoDocumento {
    JPEG("image/jpeg"),
    PNG("image/png"),
    WEBP("image/webp"),
    PDF("application/pdf");

    private final String mime;

    TipoDocumento(String mime) {
        this.mime = mime;
    }

    public String mime() {
        return mime;
    }

    static TipoDocumento detectar(byte[] b) {
        if (empieza(b, 0xFF, 0xD8, 0xFF)) return JPEG;
        if (empieza(b, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) return PNG;
        if (empieza(b, '%', 'P', 'D', 'F', '-')) return PDF;
        if (b.length >= 12 && empieza(b, 'R', 'I', 'F', 'F')
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return WEBP;
        return null;
    }

    private static boolean empieza(byte[] b, int... firma) {
        if (b.length < firma.length) return false;
        for (int i = 0; i < firma.length; i++) {
            if ((b[i] & 0xFF) != firma[i]) return false;
        }
        return true;
    }
}
