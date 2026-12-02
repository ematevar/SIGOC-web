package com.sigoc.inteligencia.application.service;

import com.sigoc.inteligencia.application.port.in.LeerFacturaUseCase;
import com.sigoc.inteligencia.application.port.out.LectorDocumentoPort;
import com.sigoc.inteligencia.domain.exception.LectorNoDisponibleException;
import com.sigoc.inteligencia.domain.model.Documento;
import com.sigoc.inteligencia.domain.model.FacturaLeida;
import com.sigoc.inteligencia.domain.service.VerificadorFactura;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;

/** Caso de uso: valida el archivo, lo hace leer y revisa el resultado. No guarda nada. */
public final class LeerFacturaService implements LeerFacturaUseCase {

    private final LectorDocumentoPort lector;
    private final VerificadorFactura verificador;
    private final Clock reloj;
    private final long maxBytes;

    public LeerFacturaService(LectorDocumentoPort lector, VerificadorFactura verificador, Clock reloj, long maxBytes) {
        this.lector = Objects.requireNonNull(lector);
        this.verificador = Objects.requireNonNull(verificador);
        this.reloj = Objects.requireNonNull(reloj);
        this.maxBytes = maxBytes;
    }

    @Override
    public FacturaLeida leer(byte[] archivo) {
        Documento documento = Documento.de(archivo, maxBytes);
        if (!lector.disponible()) {
            throw new LectorNoDisponibleException("La lectura con IA no está configurada. Registra la compra a mano.");
        }
        FacturaLeida leida = lector.leerFactura(documento);
        return verificador.verificar(leida, LocalDate.now(reloj));
    }

    @Override
    public boolean lectorDisponible() {
        return lector.disponible();
    }
}
