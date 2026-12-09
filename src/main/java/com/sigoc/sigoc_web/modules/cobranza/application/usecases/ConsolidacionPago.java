package com.sigoc.sigoc_web.modules.cobranza.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Valorizacion;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.AvisoPagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.finanzas.api.RegistroFinancieroPorOrigen;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ValorizacionPort;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Consolida en la TX existente; no captura ni abre una TX independiente. */
public final class ConsolidacionPago {
    private final PagoPort pagoPort;
    private final RegistroFinancieroPorOrigen registroFinanciero;
    private final ComprobantePort comprobantePort;
    private final ValorizacionPort valorizacionPort;
    private final Clock clock;
    private final AvisoPagoPort aviso;
    public ConsolidacionPago(PagoPort pagoPort,RegistroFinancieroPorOrigen registroFinanciero,
            ComprobantePort comprobantePort,ValorizacionPort valorizacionPort,Clock clock){
        this(pagoPort,registroFinanciero,comprobantePort,valorizacionPort,clock,(idPago,obra)->{});
    }
    public ConsolidacionPago(PagoPort pagoPort,RegistroFinancieroPorOrigen registroFinanciero,
            ComprobantePort comprobantePort,ValorizacionPort valorizacionPort,Clock clock,AvisoPagoPort aviso){
        this.pagoPort=pagoPort;this.registroFinanciero=registroFinanciero;
        this.comprobantePort=comprobantePort;this.valorizacionPort=valorizacionPort;this.clock=clock;
        this.aviso=aviso;
    }
    public Pago consolidar(ObraVista obra, Valorizacion val,
                                      Comprobante comp, BigDecimal montoPen, String metodo, String codigoOp,
                                      String pasarela, String idOrdenExterna, String idCapturaExterna,
                                      BigDecimal montoCobro, String monedaCobro, BigDecimal tc,
                                      String marca, String ultimos4, String conceptoIngreso) {
        Pago pago = new Pago();
        pago.setIdObra(obra.getIdObra());
        pago.setIdValorizacion(val != null ? val.getIdValorizacion() : null);
        pago.setIdComprobante(comp != null ? comp.getIdComprobante() : null);
        pago.setMonto(montoPen);
        pago.setMetodoPago(metodo);
        pago.setCodigoOperacion(codigoOp);
        pago.setPasarela(pasarela);
        pago.setIdOrdenExterna(idOrdenExterna);
        pago.setIdCapturaExterna(idCapturaExterna);
        pago.setMontoCobro(montoCobro);
        pago.setMonedaCobro(monedaCobro);
        pago.setTipoCambio(tc);
        pago.setMarcaTarjeta(marca);
        pago.setUltimos4(ultimos4);
        pago.setMotivo("Aprobado");
        pago.setFechaPago(LocalDateTime.now(clock));
        pago.setEstado("APROBADO");
        pago.setActivo(true);
        Pago pagoGuardado = pagoPort.guardar(pago);

        Integer idIngreso = registroFinanciero.registrarPagoAprobado(new RegistroFinancieroPorOrigen.PagoAprobado(
                obra.getIdObra(), pagoGuardado.getIdPago(), LocalDate.now(clock), conceptoIngreso, montoPen));

        pagoGuardado.setIdIngresoGenerado(idIngreso);
        // Identificador de respuesta derivado: solo ingreso.id_pago se persiste.

        if (comp != null) {
            comp.setEstado("PAGADO");
            comprobantePort.guardar(comp);
        }
        if (val != null) {
            val.setEstado("PAGADA");
            valorizacionPort.guardar(val);
        }
        aviso.pagoRegistrado(pagoGuardado.getIdPago(), obra.getNombre());
        return pagoGuardado;
    }
}
