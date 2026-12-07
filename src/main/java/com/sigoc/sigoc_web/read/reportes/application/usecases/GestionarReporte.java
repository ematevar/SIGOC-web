package com.sigoc.sigoc_web.read.reportes.application.usecases;

import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.read.reportes.api.FormatoExportacion;
import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import com.sigoc.sigoc_web.read.reportes.api.TipoReporte;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.read.reportes.api.GenerarReporteUseCase;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ExportadorReportePort;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ReporteQueryPort;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.time.LocalDate;
import java.time.Clock;
import java.math.BigDecimal;
import com.sigoc.sigoc_web.read.reportes.api.TableroGerencial;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ControlGerencialQueryPort;
import com.sigoc.sigoc_web.read.reportes.domain.services.CalculoEvm;

/**
 * CU-16: Generación y exportación de reportes gerenciales (GERENTE y CONTADOR).
 */
public class GestionarReporte implements GenerarReporteUseCase {

    private final ReporteQueryPort reporteQueryPort;
    private final ExportadorReportePort exportadorPort;
    private final ControlGerencialQueryPort control;
    private final Clock clock;
    private final BigDecimal factor;

    public GestionarReporte(ReporteQueryPort reporteQueryPort, ExportadorReportePort exportadorPort) {
        this(reporteQueryPort, exportadorPort, null, Clock.systemDefaultZone(), new BigDecimal("2.10"));
    }
    public GestionarReporte(ReporteQueryPort reporteQueryPort, ExportadorReportePort exportadorPort,
                            ControlGerencialQueryPort control, Clock clock, BigDecimal factor) {
        if (factor == null || factor.compareTo(BigDecimal.ONE) < 0) throw new IllegalArgumentException("Factor de carga social mínimo: 1.00");
        this.reporteQueryPort = reporteQueryPort;
        this.exportadorPort = exportadorPort;
        this.control = control;
        this.clock = clock;
        this.factor = factor;
    }

    @Override
    public TableroGerencial tablero(UsuarioSesion actor, Integer idObra, LocalDate corte) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GENERAR_REPORTES);
        LocalDate fecha = corte == null ? LocalDate.now(clock) : corte;
        if (fecha.isAfter(LocalDate.now(clock))) throw new ReglaNegocioException("La fecha de corte no puede ser futura.");
        var evm = CalculoEvm.calcular(control.consultarEvm(idObra == null ? 0 : idObra, fecha), fecha, factor);
        var compras = compras(actor,idObra,null);
        return new TableroGerencial(fecha,compras.fechaCorte(),factor,evm.global(),evm.obras(),compras.materiales(),compras.totalSoles());
    }

    @Override
    public com.sigoc.sigoc_web.read.reportes.api.ComprasRequeridas compras(UsuarioSesion actor,Integer idObra,LocalDate corte) {
        PoliticaAcceso.verificar(actor,PoliticaAcceso.Permiso.GENERAR_REPORTES);
        LocalDate fecha = corte == null ? LocalDate.now(clock) : corte;
        if (!fecha.equals(LocalDate.now(clock))) throw new ReglaNegocioException("La cobertura usa stock actual; consulta compras con la fecha de hoy.");
        return com.sigoc.sigoc_web.read.reportes.domain.services.CalculoCobertura.calcular(control.consultarCobertura(idObra==null?0:idObra,fecha),fecha);
    }

    @Override
    public Reporte generar(UsuarioSesion actor, TipoReporte tipo, Integer idObra,
                           LocalDate desde, LocalDate hasta) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GENERAR_REPORTES);
        if (tipo == null) {
            throw new ReglaNegocioException("Especifica el tipo de reporte.");
        }
        if (desde != null && hasta != null && hasta.isBefore(desde)) {
            throw new ReglaNegocioException("La fecha final del filtro no puede ser anterior a la fecha inicial.");
        }
        int obraFiltro = (idObra == null || idObra <= 0) ? 0 : idObra;
        return switch (tipo) {
            case CURVA_S -> reporteQueryPort.consultarCurvaS(obraFiltro, desde, hasta);
            case CONSUMO_MATERIALES -> reporteQueryPort.consultarConsumoMateriales(obraFiltro, desde, hasta);
            case PERSONAL_PRODUCTIVIDAD -> reporteQueryPort.consultarPersonalProductividad(obraFiltro, desde, hasta);
            case FINANCIERO -> reporteQueryPort.consultarFinanciero(obraFiltro, desde, hasta);
            case VALORIZACIONES_COBRANZAS -> reporteQueryPort.consultarValorizacionesCobranzas(obraFiltro, desde, hasta);
        };
    }

    @Override
    public byte[] exportar(UsuarioSesion actor, TipoReporte tipo, FormatoExportacion formato,
                           Integer idObra, LocalDate desde, LocalDate hasta) {
        if (formato == null) {
            throw new ReglaNegocioException("Especifica el formato de exportación.");
        }
        Reporte reporte = generar(actor, tipo, idObra, desde, hasta);
        return exportadorPort.exportar(reporte, formato);
    }
}
