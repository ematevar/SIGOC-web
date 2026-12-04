package com.sigoc.sigoc_web.modules.cobranza.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.services.ControlIntentosPago;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

/** Politica temporal y registro de rechazos; conserva la TX del llamador. */
public final class IntentosPago {
    private final com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.OrigenIntentoPagoPort origen;
    private final PagoPort pagoPort;
    private final Clock clock;
    private final int horasVigenciaEnlace;
    public IntentosPago(PagoPort pagoPort,Clock clock,int horasVigenciaEnlace){
        this(pagoPort,clock,horasVigenciaEnlace,()->"INTERNO");
    }
    public IntentosPago(PagoPort pagoPort,Clock clock,int horasVigenciaEnlace,
            com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.OrigenIntentoPagoPort origen) {
        this.origen=origen;
        this.pagoPort=pagoPort;this.clock=clock;this.horasVigenciaEnlace=horasVigenciaEnlace;
    }
    public ControlIntentosPago.Estado estadoIntentos(Comprobante comp, LocalDateTime ahora) {
        LocalDateTime desde = comp.getVenceEl() != null ? comp.getVenceEl().minusHours(horasVigenciaEnlace) : null;
        return ControlIntentosPago.evaluar(pagoPort.findFechasRechazosPorOrigen(comp.getIdComprobante(), desde, origen.clave()), ahora);
    }

    public String mensajeTrasRechazo(Comprobante comp, String motivo) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        ControlIntentosPago.Estado intentos = estadoIntentos(comp, ahora);
        String base = motivo == null || motivo.isBlank() ? "Pago rechazado." : motivo.trim();
        if (intentos.bloqueado()) {
            return base + " Llegaste al límite de " + ControlIntentosPago.MAX_INTENTOS_RECHAZADOS
                    + " intentos: el enlace queda bloqueado por " + ControlIntentosPago.BLOQUEO.toMinutes() + " minutos.";
        }
        return base + " Te quedan " + intentos.intentosRestantes() + " intento(s).";
    }

    public Pago registrarIntentoRechazado(Integer idObra, Integer idValorizacion,
                                          Integer idComprobante, BigDecimal monto, String metodoPago, String pasarela,
                                          String idOrdenExterna, String idCapturaExterna,
                                          BigDecimal montoCobro, String monedaCobro, BigDecimal tc,
                                          String marca, String ultimos4, String motivo) {
        Pago intento = new Pago();
        intento.setClaveOrigen(origen.clave());
        intento.setIdObra(idObra);
        intento.setIdValorizacion(idValorizacion);
        intento.setIdComprobante(idComprobante);
        intento.setMonto(monto);
        intento.setMetodoPago(metodoPago);
        intento.setCodigoOperacion("REJ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        intento.setPasarela(pasarela);
        intento.setIdOrdenExterna(idOrdenExterna);
        intento.setIdCapturaExterna(idCapturaExterna);
        intento.setMontoCobro(montoCobro);
        intento.setMonedaCobro(monedaCobro);
        intento.setTipoCambio(tc);
        intento.setMarcaTarjeta(marca);
        intento.setUltimos4(ultimos4);
        intento.setMotivo(motivo != null && motivo.length() > 250 ? motivo.substring(0, 250) : motivo);
        intento.setFechaPago(LocalDateTime.now(clock));
        intento.setEstado("RECHAZADO");
        intento.setActivo(true);
        return pagoPort.guardar(intento);
    }
}
