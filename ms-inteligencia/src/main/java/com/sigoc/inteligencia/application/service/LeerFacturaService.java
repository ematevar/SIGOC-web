package com.sigoc.inteligencia.application.service;

import com.sigoc.inteligencia.application.port.in.LeerFacturaUseCase;
import com.sigoc.inteligencia.application.port.out.LectorDocumentoPort;
import com.sigoc.inteligencia.application.port.out.LectorQrPort;
import com.sigoc.inteligencia.domain.exception.LectorNoDisponibleException;
import com.sigoc.inteligencia.domain.model.DatosQrSunat;
import com.sigoc.inteligencia.domain.model.Documento;
import com.sigoc.inteligencia.domain.model.FacturaLeida;
import com.sigoc.inteligencia.domain.service.ComparadorQr;
import com.sigoc.inteligencia.domain.service.VerificadorFactura;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/**
 * Caso de uso: valida el archivo, lo hace leer con IA, revisa el resultado y, si la foto
 * trae el QR de SUNAT, compara los datos clave con él. No guarda nada.
 */
public final class LeerFacturaService implements LeerFacturaUseCase {

    private final LectorDocumentoPort lector;
    private final LectorQrPort lectorQr;
    private final VerificadorFactura verificador;
    private final ComparadorQr comparadorQr;
    private final Clock reloj;
    private final long maxBytes;

    public LeerFacturaService(LectorDocumentoPort lector, LectorQrPort lectorQr, VerificadorFactura verificador,
                              ComparadorQr comparadorQr, Clock reloj, long maxBytes) {
        this.lector = Objects.requireNonNull(lector);
        this.lectorQr = Objects.requireNonNull(lectorQr);
        this.verificador = Objects.requireNonNull(verificador);
        this.comparadorQr = Objects.requireNonNull(comparadorQr);
        this.reloj = Objects.requireNonNull(reloj);
        this.maxBytes = maxBytes;
    }

    @Override
    public FacturaLeida leer(byte[] archivo) {
        Documento documento = Documento.de(archivo, maxBytes);
        if (!lector.disponible()) {
            throw new LectorNoDisponibleException("La lectura con IA no está configurada. Registra la compra a mano.");
        }
        FacturaLeida revisada = verificador.verificar(lector.leerFactura(documento), LocalDate.now(reloj));
        return datosDelQr(documento)
                .map(qr -> comparadorQr.comparar(revisada, qr))
                .orElse(revisada);
    }

    /** El QR es opcional: si falla por cualquier motivo, la lectura con IA se entrega igual. */
    private Optional<DatosQrSunat> datosDelQr(Documento documento) {
        try {
            return lectorQr.leerTexto(documento).flatMap(DatosQrSunat::interpretar);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    @Override
    public boolean lectorDisponible() {
        return lector.disponible();
    }
}
