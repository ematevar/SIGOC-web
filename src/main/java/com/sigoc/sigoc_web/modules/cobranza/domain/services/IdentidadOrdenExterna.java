package com.sigoc.sigoc_web.modules.cobranza.domain.services;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
public final class IdentidadOrdenExterna {
    private IdentidadOrdenExterna() {}
    public static void validar(String id) {
        if(id==null || !id.matches("[A-Za-z0-9_-]{1,64}"))
            throw new ReglaNegocioException("Identificador de orden externa inválido (máximo 64 caracteres).");
    }
}
