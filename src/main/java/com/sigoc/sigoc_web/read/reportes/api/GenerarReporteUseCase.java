package com.sigoc.sigoc_web.read.reportes.api;

import com.sigoc.sigoc_web.shared.kernel.OperacionSoloLectura;

import com.sigoc.sigoc_web.read.reportes.api.FormatoExportacion;
import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import com.sigoc.sigoc_web.read.reportes.api.TipoReporte;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;

import java.time.LocalDate;

/**
 * CU-16: Generación y exportación de reportes gerenciales (Curva S, Consumo, Personal, Financiero).
 */
public interface GenerarReporteUseCase {
    @OperacionSoloLectura
    TableroGerencial tablero(UsuarioSesion actor, Integer idObra, LocalDate corte);
    @OperacionSoloLectura
    ComprasRequeridas compras(UsuarioSesion actor, Integer idObra, LocalDate corte);
    @OperacionSoloLectura
    Reporte generar(UsuarioSesion actor, TipoReporte tipo, Integer idObra, LocalDate desde, LocalDate hasta);

    @OperacionSoloLectura
    byte[] exportar(UsuarioSesion actor, TipoReporte tipo, FormatoExportacion formato,
                    Integer idObra, LocalDate desde, LocalDate hasta);
}
