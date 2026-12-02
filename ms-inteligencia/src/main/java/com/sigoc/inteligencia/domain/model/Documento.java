package com.sigoc.inteligencia.domain.model;

import com.sigoc.inteligencia.domain.exception.DocumentoInvalidoException;

import java.util.Arrays;

/**
 * Foto o PDF de un comprobante. El tipo se decide por la firma del archivo
 * (sus primeros bytes), no por lo que diga el navegador.
 */
public final class Documento {

    private final byte[] contenido;
    private final TipoDocumento tipo;

    private Documento(byte[] contenido, TipoDocumento tipo) {
        this.contenido = contenido;
        this.tipo = tipo;
    }

    public static Documento de(byte[] contenido, long maxBytes) {
        if (contenido == null || contenido.length == 0) {
            throw new DocumentoInvalidoException("Adjunta la foto o el PDF de la factura.");
        }
        if (contenido.length > maxBytes) {
            throw new DocumentoInvalidoException("El archivo supera el tamaño máximo de "
                    + (maxBytes / (1024 * 1024)) + " MB.");
        }
        TipoDocumento tipo = TipoDocumento.detectar(contenido);
        if (tipo == null) {
            throw new DocumentoInvalidoException("Formato no admitido. Usa una foto JPG, PNG o WEBP, o un PDF.");
        }
        return new Documento(Arrays.copyOf(contenido, contenido.length), tipo);
    }

    public byte[] contenido() {
        return Arrays.copyOf(contenido, contenido.length);
    }

    public TipoDocumento tipo() {
        return tipo;
    }

    public int tamanio() {
        return contenido.length;
    }
}
