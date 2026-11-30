package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.domain.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.domain.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.domain.models.AuditoriaEvento;
import com.sigoc.sigoc_web.domain.models.Cliente;
import com.sigoc.sigoc_web.domain.models.Comprobante;
import com.sigoc.sigoc_web.domain.models.Obra;
import com.sigoc.sigoc_web.domain.models.Pago;
import com.sigoc.sigoc_web.domain.models.TipoCambio;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.domain.models.Valorizacion;
import com.sigoc.sigoc_web.domain.ports.in.GestionarCobranzaUseCase;
import com.sigoc.sigoc_web.domain.ports.out.AuditoriaEventoPort;
import com.sigoc.sigoc_web.domain.ports.out.ClientePort;
import com.sigoc.sigoc_web.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.domain.ports.in.RegistroFinancieroPorOrigen;
import com.sigoc.sigoc_web.domain.ports.out.ObraPort;
import com.sigoc.sigoc_web.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.domain.ports.out.PasarelaPagoExternaPort;
import com.sigoc.sigoc_web.domain.ports.out.TipoCambioPort;
import com.sigoc.sigoc_web.domain.ports.out.ValorizacionPort;
import com.sigoc.sigoc_web.domain.services.ControlIntentosPago;
import com.sigoc.sigoc_web.domain.services.PoliticaAcceso;
import com.sigoc.sigoc_web.domain.validators.ValidadorSigoc;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Consolida en la TX existente; no captura ni abre una TX independiente. */
public final class ConsolidacionPago {
    private final PagoPort pagoPort;
    private final RegistroFinancieroPorOrigen registroFinanciero;
    private final ComprobantePort comprobantePort;
    private final ValorizacionPort valorizacionPort;
    private final Clock clock;
    public ConsolidacionPago(PagoPort pagoPort,RegistroFinancieroPorOrigen registroFinanciero,
            ComprobantePort comprobantePort,ValorizacionPort valorizacionPort,Clock clock){
        this.pagoPort=pagoPort;this.registroFinanciero=registroFinanciero;
        this.comprobantePort=comprobantePort;this.valorizacionPort=valorizacionPort;this.clock=clock;
    }
    public Pago consolidar(Obra obra, Valorizacion val,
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
        pagoGuardado = pagoPort.guardar(pagoGuardado);

        if (comp != null) {
            comp.setEstado("PAGADO");
            comprobantePort.guardar(comp);
        }
        if (val != null) {
            val.setEstado("PAGADA");
            valorizacionPort.guardar(val);
        }
        return pagoGuardado;
    }
}
