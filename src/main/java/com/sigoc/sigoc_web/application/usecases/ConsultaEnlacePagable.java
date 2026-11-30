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

/** Consulta y politica de enlace; el llamador decide si usa su TX de escritura. */
public final class ConsultaEnlacePagable {
    private final ComprobantePort comprobantePort;
    private final ValorizacionPort valorizacionPort;
    private final ObraPort obraPort;
    private final PagoPort pagoPort;
    private final Clock clock;
    private final int horasVigenciaEnlace;
    public ConsultaEnlacePagable(ComprobantePort comprobantePort, ValorizacionPort valorizacionPort,
            ObraPort obraPort, PagoPort pagoPort, Clock clock, int horasVigenciaEnlace){
        this.comprobantePort=comprobantePort;this.valorizacionPort=valorizacionPort;
        this.obraPort=obraPort;this.pagoPort=pagoPort;this.clock=clock;this.horasVigenciaEnlace=horasVigenciaEnlace;
    }
    public record ContextoEnlace(Comprobante comprobante, Valorizacion valorizacion, Obra obra) {}
    public Comprobante consultar(String codigoPago){
        return comprobantePort.findByCodigoPago(codigoPago == null ? "" : codigoPago.trim())
                .filter(Comprobante::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("El enlace de pago no existe o ya no está disponible."));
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
        ControlIntentosPago.Estado intentos = ControlIntentosPago.evaluar(pagoPort.findFechasRechazosDesde(comp.getIdComprobante(),
                comp.getVenceEl() != null ? comp.getVenceEl().minusHours(horasVigenciaEnlace) : null), ahora);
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
        Obra obra = obraPort.findById(val.getIdObra()).orElse(null);
        if (obra == null || !obra.isOperable()) {
            throw new ReglaNegocioException("La obra asociada se encuentra cerrada.");
        }
        return new ContextoEnlace(comp, val, obra);

    }
}
