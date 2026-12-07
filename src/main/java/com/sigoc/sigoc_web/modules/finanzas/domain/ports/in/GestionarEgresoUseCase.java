package com.sigoc.sigoc_web.modules.finanzas.domain.ports.in;

import com.sigoc.sigoc_web.shared.kernel.OperacionSoloLectura;

import com.sigoc.sigoc_web.modules.finanzas.domain.models.Egreso;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * CU-15: Registro y consulta de egresos financieros por obra.
 */
public interface GestionarEgresoUseCase {
    Egreso imputar(UsuarioSesion actor, Integer idEgreso, Integer idPartida);
    @OperacionSoloLectura
    List<Egreso> listar(UsuarioSesion actor, Integer idObra);

    Egreso registrar(UsuarioSesion actor, Integer idObra, LocalDate fecha, String concepto, BigDecimal monto);
}
