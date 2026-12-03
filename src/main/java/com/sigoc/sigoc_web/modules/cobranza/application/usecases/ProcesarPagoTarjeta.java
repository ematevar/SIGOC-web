package com.sigoc.sigoc_web.modules.cobranza.application.usecases;

import com.sigoc.sigoc_web.shared.kernel.exceptions.PagoRechazadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Valorizacion;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoTarjetaUseCase;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaTarjetaPort;

import java.time.Clock;

/**
 * CU-24: Procesamiento de pagos en línea mediante tarjeta simulada (entorno educativo).
 */
public class ProcesarPagoTarjeta implements ProcesarPagoTarjetaUseCase {

    private final ConsultaEnlacePagable enlaces;
    private final IntentosPago intentos;
    private final ConsolidacionPago consolidacion;
    private final PasarelaTarjetaPort pasarelaTarjetaPort;
    private final Clock clock;
    private final AuditoriaEventoPort auditoriaPort;

    public ProcesarPagoTarjeta(PasarelaTarjetaPort pasarelaTarjetaPort, Clock clock, AuditoriaEventoPort auditoriaPort, ConsultaEnlacePagable enlaces, IntentosPago intentos, ConsolidacionPago consolidacion) {
        this.consolidacion = consolidacion;
        this.intentos = intentos;
        this.enlaces = enlaces;

        this.pasarelaTarjetaPort = pasarelaTarjetaPort;
        this.clock = clock;

        this.auditoriaPort = auditoriaPort;
    }

    @Override
    public Pago cobrarTarjetaPublica(String codigoPago, String numeroTarjeta, String titular,
                                     String vencimiento, String cvv) {
        if (pasarelaTarjetaPort == null) {
            throw new ReglaNegocioException("Pasarela de tarjeta simulada no disponible.");
        }
        ConsultaEnlacePagable.ContextoEnlace ctx = enlaces.validar(codigoPago, true);
        Comprobante comp = ctx.comprobante();
        Valorizacion val = ctx.valorizacion();
        ObraVista obra = ctx.obra();

        PasarelaTarjetaPort.ResultadoTarjeta res = pasarelaTarjetaPort.cobrarTarjeta(
                numeroTarjeta, titular, vencimiento, cvv, comp.getTotal());

        if (!res.aprobado()) {
            this.intentos.registrarIntentoRechazado(obra.getIdObra(), val.getIdValorizacion(),
                    comp.getIdComprobante(), comp.getTotal(), "TARJETA_SIMULADA", "PASARELA_SIMULADA",
                    null, null, comp.getTotal(), "PEN", null, res.marcaTarjeta(), res.ultimos4(), res.motivo());
            auditar("PAGO_TARJETA_RECHAZADO", String.valueOf(comp.getIdComprobante()), "RECHAZADO", res.motivo());
            throw new PagoRechazadoException(
                    this.intentos.mensajeTrasRechazo(comp, res.motivo()));
        }

        Pago aprobado = consolidacion.consolidar(obra, val, comp, comp.getTotal(), "TARJETA_SIMULADA", res.codigoOperacion(),
                "PASARELA_SIMULADA", null, null, comp.getTotal(), "PEN", null,
                res.marcaTarjeta(), res.ultimos4(),
                "Cobro tarjeta " + res.marcaTarjeta() + " *" + res.ultimos4() + " - " + comp.getSerieNumero());
        auditar("PAGO_TARJETA_APROBADO", String.valueOf(aprobado.getIdPago()), "EXITO",
                "Comprobante " + comp.getSerieNumero() + " tarjeta *" + res.ultimos4());
        return aprobado;
    }

    private void auditar(String accion, String idEntidad, String resultado, String detalle) {
        if (auditoriaPort != null) {
            auditoriaPort.registrar(AuditoriaEvento.crear(
                    clock, null, accion, "pago", idEntidad, resultado, detalle));
        }
    }
}
