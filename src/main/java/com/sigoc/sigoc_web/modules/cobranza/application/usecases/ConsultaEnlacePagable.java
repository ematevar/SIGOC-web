package com.sigoc.sigoc_web.modules.cobranza.application.usecases;
import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Valorizacion;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaObrasApi;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ValorizacionPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.services.ControlIntentosPago;

import java.time.Clock;
import java.time.LocalDateTime;

/** Consulta y politica de enlace; el llamador decide si usa su TX de escritura. */
public final class ConsultaEnlacePagable {
    private final ComprobantePort comprobantePort;
    private final ValorizacionPort valorizacionPort;
    private final ConsultaObrasApi obraPort;
    private final IntentosPago intentos;
    private final Clock clock;
    public ConsultaEnlacePagable(ComprobantePort comprobantePort, ValorizacionPort valorizacionPort, ConsultaObrasApi obraPort, Clock clock, IntentosPago intentos){
        this.intentos=intentos;
        this.comprobantePort=comprobantePort;this.valorizacionPort=valorizacionPort;
        this.obraPort=obraPort;this.clock=clock;
    }
    public record ContextoEnlace(Comprobante comprobante, Valorizacion valorizacion, ObraVista obra) {}
    public Comprobante consultar(String codigoPago){
        Comprobante comp = comprobantePort.findByCodigoPago(codigoPago == null ? "" : codigoPago.trim())
                .filter(Comprobante::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("El enlace de pago no existe o ya no está disponible."));
        exigirVigenciaPublica(comp, false);
        return comp;
    }
    public void exigirVigenciaPublica(Comprobante comp, boolean inclusoPagado) {
        if ((inclusoPagado || !"PAGADO".equalsIgnoreCase(comp.getEstado())) && !comp.esEnlaceVigente(LocalDateTime.now(clock)))
            throw new ReglaNegocioException("El enlace de pago ha expirado (vigencia 72h). Solicita su renovación al contador.");
    }
    public ContextoEnlace validar(String codigoPago,boolean bloquear){
        if (codigoPago == null || codigoPago.isBlank()) {
            throw new RecursoNoEncontradoException("Enlace de pago inválido.");
        }
        Comprobante comp = comprobantePort.findByCodigoPago(codigoPago.trim())
                .filter(Comprobante::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("El enlace de pago no existe o fue anulado."));
        if (bloquear) {
            comp = comprobantePort.findByIdParaActualizar(comp.getIdComprobante()).orElse(comp);
        }
        if (!comp.esPagable()) {
            throw new ReglaNegocioException("Este comprobante ya fue pagado o se encuentra en proceso de cobro.");
        }
        LocalDateTime ahora = LocalDateTime.now(clock);
        if (!comp.esEnlaceVigente(ahora)) {
            throw new ReglaNegocioException("El enlace de pago ha expirado (vigencia 72h). Solicita su renovación al contador.");
        }
        ControlIntentosPago.Estado intentos = this.intentos.estadoIntentos(comp, ahora);
        if (intentos.bloqueado()) {
            throw new ReglaNegocioException("Superaste el límite de " + ControlIntentosPago.MAX_INTENTOS_RECHAZADOS
                    + " intentos de pago. Por seguridad el enlace está bloqueado. Vuelve a intentar en "
                    + intentos.minutosRestantes(ahora) + " minuto(s) o comunícate con la empresa.");
        }
        Valorizacion val = (bloquear
                ? valorizacionPort.findByIdParaActualizar(comp.getIdValorizacion())
                : valorizacionPort.findById(comp.getIdValorizacion()))
                .filter(Valorizacion::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("La valorización asociada no existe."));
        if (val.estaPagada()) {
            throw new ReglaNegocioException("La valorización ya fue pagada.");
        }
        ObraVista obra = obraPort.findById(val.getIdObra()).orElse(null);
        if (obra == null || !obra.isOperable()) {
            throw new ReglaNegocioException("La obra asociada se encuentra cerrada.");
        }
        return new ContextoEnlace(comp, val, obra);

    }
}
