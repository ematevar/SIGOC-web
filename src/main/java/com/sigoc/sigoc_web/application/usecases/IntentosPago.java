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

/** Politica temporal y registro de rechazos; conserva la TX del llamador. */
public final class IntentosPago {
    private final PagoPort pagoPort;
    private final Clock clock;
    private final int horasVigenciaEnlace;
    public IntentosPago(PagoPort pagoPort,Clock clock,int horasVigenciaEnlace){
        this.pagoPort=pagoPort;this.clock=clock;this.horasVigenciaEnlace=horasVigenciaEnlace;
    }
    public ControlIntentosPago.Estado estadoIntentos(Comprobante comp, LocalDateTime ahora) {
        LocalDateTime desde = comp.getVenceEl() != null ? comp.getVenceEl().minusHours(horasVigenciaEnlace) : null;
        return ControlIntentosPago.evaluar(pagoPort.findFechasRechazosDesde(comp.getIdComprobante(), desde), ahora);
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

    public void registrarIntentoRechazado(Integer idObra, Integer idValorizacion,
                                          Integer idComprobante, BigDecimal monto, String metodoPago, String pasarela,
                                          String idOrdenExterna, String idCapturaExterna,
                                          BigDecimal montoCobro, String monedaCobro, BigDecimal tc,
                                          String marca, String ultimos4, String motivo) {
        Pago intento = new Pago();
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
        pagoPort.guardar(intento);
    }
}
