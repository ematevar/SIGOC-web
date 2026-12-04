package com.sigoc.sigoc_web.modules.cobranza.application.usecases;

import com.sigoc.sigoc_web.shared.kernel.exceptions.PagoRechazadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Valorizacion;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoExternoUseCase;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaObrasApi;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TipoCambioPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TransaccionPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ValorizacionPort;

import com.sigoc.sigoc_web.modules.cobranza.domain.services.CotizacionCobro;
import java.math.BigDecimal;
import java.time.Clock;

/**
 * CU-20: Procesamiento de pagos en línea mediante pasarela externa agnóstica al proveedor (QA-08).
 * Utiliza dos transacciones cortas con estado intermedio PENDIENTE_CAPTURA para ejecutar
 * la llamada HTTP externa fuera de cualquier bloqueo pesimista de base de datos.
 */
public class ProcesarPagoExterno implements ProcesarPagoExternoUseCase {

    private static final BigDecimal TOLERANCIA_USD = new BigDecimal("0.02");
    public static final String ESTADO_PENDIENTE_CAPTURA = "PENDIENTE_CAPTURA";

    private final ConsultaEnlacePagable enlaces;
    private final IntentosPago intentos;
    private final ConsolidacionPago consolidacion;
    private final PagoPort pagoPort;
    private final ConsultaObrasApi obraPort;
    private final ValorizacionPort valorizacionPort;
    private final ComprobantePort comprobantePort;
    private final TipoCambioPort tipoCambioPort;
    private final PasarelaPagoExternaPort pasarelaExternaPort;
    private final TransaccionPort transaccionPort;
    private final Clock clock;
    private final AuditoriaEventoPort auditoriaPort;

    public ProcesarPagoExterno(PagoPort pagoPort, ConsultaObrasApi obraPort, ValorizacionPort valorizacionPort, ComprobantePort comprobantePort, TipoCambioPort tipoCambioPort, PasarelaPagoExternaPort pasarelaExternaPort, TransaccionPort transaccionPort, Clock clock, AuditoriaEventoPort auditoriaPort, ConsultaEnlacePagable enlaces, IntentosPago intentos, ConsolidacionPago consolidacion) {
        this.consolidacion = consolidacion;
        this.intentos = intentos;
        this.enlaces = enlaces;
        this.pagoPort = pagoPort;
        this.obraPort = obraPort;
        this.valorizacionPort = valorizacionPort;
        this.comprobantePort = comprobantePort;

        this.tipoCambioPort = tipoCambioPort;
        this.pasarelaExternaPort = pasarelaExternaPort;
        this.transaccionPort = java.util.Objects.requireNonNull(transaccionPort, "TransaccionPort es obligatorio");
        this.clock = clock;

        this.auditoriaPort = auditoriaPort;
    }

    private record ReservaCaptura(
            Integer idComprobante,
            Integer idValorizacion,
            Integer idObra,
            String serieNumero,
            BigDecimal totalPen,
            BigDecimal montoUsdEsperado,
            BigDecimal tipoCambio
    ) {
    }

    @Override
    public OrdenPagoExterno crearOrdenPublica(String codigoPago, String returnUrl, String cancelUrl) {
        if (pasarelaExternaPort == null) {
            throw new ReglaNegocioException("Pasarela externa de pagos no disponible.");
        }
        ConsultaEnlacePagable.ContextoEnlace ctx = enlaces.validar(codigoPago, false);
        BigDecimal tc = CotizacionCobro.valor(tipoCambioPort);
        BigDecimal montoUsd = CotizacionCobro.aUsd(ctx.comprobante().getTotal(), tc);
        PasarelaPagoExternaPort.OrdenExterna orden = pasarelaExternaPort.crearOrden(
                montoUsd, "USD", ctx.comprobante().getSerieNumero(),
                "SIGOC " + ctx.comprobante().getSerieNumero() + " - " + ctx.obra().getNombre(),
                returnUrl, cancelUrl);
        return new OrdenPagoExterno(orden.idOrdenExterna(), orden.approvalUrl(),
                ctx.comprobante().getTotal(), montoUsd, tc);
    }

    @Override
    public Pago capturarPublico(String codigoPago, String idOrdenExterna) {
        if (pasarelaExternaPort == null) {
            throw new ReglaNegocioException("Pasarela externa de pagos no disponible.");
        }
        com.sigoc.sigoc_web.modules.cobranza.domain.services.IdentidadOrdenExterna.validar(idOrdenExterna);
        var previo = enlaces.validar(codigoPago, false);
        var usdPrevio = CotizacionCobro.aUsd(previo.comprobante().getTotal(), CotizacionCobro.valor(tipoCambioPort));
        transaccionPort.ejecutarSinTransaccion(() -> {
            pasarelaExternaPort.verificarVinculoOrden(idOrdenExterna, previo.comprobante().getSerieNumero(), usdPrevio);
            return null;
        });
        String proveedor = pasarelaExternaPort.nombreProveedor();

        // Fase 1 (TX corta): validar, reservar comprobante en PENDIENTE_CAPTURA y liberar bloqueo pesimista
        ReservaCaptura reserva = transaccionPort.ejecutarNueva(() -> {
            ConsultaEnlacePagable.ContextoEnlace ctx = enlaces.validar(codigoPago, true);
            Comprobante comp = ctx.comprobante();
            comp.setEstado(ESTADO_PENDIENTE_CAPTURA);
            comprobantePort.guardar(comp);
            BigDecimal tc = CotizacionCobro.valor(tipoCambioPort);
            BigDecimal montoUsdEsperado = CotizacionCobro.aUsd(comp.getTotal(), tc);
            if (montoUsdEsperado.compareTo(usdPrevio) != 0)
                throw new ReglaNegocioException("La cotización cambió; genera y aprueba una nueva orden antes de cobrar.");
            return new ReservaCaptura(
                    comp.getIdComprobante(),
                    ctx.valorizacion().getIdValorizacion(),
                    ctx.obra().getIdObra(),
                    comp.getSerieNumero(),
                    comp.getTotal(),
                    montoUsdEsperado,
                    tc
            );
        });

        // Fase 2 (sin TX ni lock en BD): llamada HTTP hacia la pasarela externa
        PasarelaPagoExternaPort.ResultadoCaptura cap;
        try {
            cap = pasarelaExternaPort.capturarOrden(idOrdenExterna);
        } catch (RuntimeException ex) {
            registrarIncertidumbre(reserva, idOrdenExterna);
            throw new ReglaNegocioException("Resultado de captura desconocido; mantener pendiente y solicitar revisión. No repetir el cobro.");
        }

        if (cap == null || cap.resultado() == PasarelaPagoExternaPort.Resultado.DESCONOCIDO) {
            registrarIncertidumbre(reserva, idOrdenExterna);
            throw new ReglaNegocioException("Resultado de captura desconocido; mantener pendiente y solicitar revisión. No repetir el cobro.");
        }

        // Fase 3 (TX corta): consolidar pago aprobado o revertir estado a EMITIDO registrando rechazo
        return transaccionPort.ejecutarNuevaSinRollbackPagoRechazado(() -> {
            Comprobante comp = comprobantePort.findByIdParaActualizar(reserva.idComprobante())
                    .orElseThrow(() -> new RecursoNoEncontradoException("El comprobante no existe."));
            Valorizacion val = valorizacionPort.findByIdParaActualizar(reserva.idValorizacion())
                    .orElseThrow(() -> new RecursoNoEncontradoException("La valorización asociada no existe."));
            ObraVista obra = obraPort.findById(reserva.idObra())
                    .orElseThrow(() -> new RecursoNoEncontradoException("La obra asociada no existe."));

            if (cap.idCapturaExterna() != null && pagoPort.findByIdCapturaExterna(cap.idCapturaExterna()).isPresent()) {
                comp.setEstado("EMITIDO");
                comprobantePort.guardar(comp);
                throw new ReglaNegocioException("Esta operación de pago externo ya fue registrada anteriormente.");
            }

            boolean monedaOk = "USD".equalsIgnoreCase(cap.moneda());
            boolean montoOk = cap.montoCapturado() != null
                    && cap.montoCapturado().subtract(reserva.montoUsdEsperado()).abs().compareTo(TOLERANCIA_USD) <= 0;

            if (cap.aprobado() && (!monedaOk || !montoOk)) {
                auditar("CAPTURA_LEGACY_DISCREPANTE", String.valueOf(comp.getIdComprobante()), "REVISION", "No reabrir ni repetir captura; escalar a GERENTE.");
                throw new PagoRechazadoException("Captura con discrepancia; mantener pendiente y escalar a GERENTE.");
            }
            if (!cap.aprobado()) {
                comp.setEstado("EMITIDO");
                comprobantePort.guardar(comp);
                String motivo = !cap.aprobado() ? cap.motivo()
                        : "El importe capturado (" + cap.montoCapturado() + " " + cap.moneda()
                        + ") no coincide con el esperado (" + reserva.montoUsdEsperado() + " USD).";
                this.intentos.registrarIntentoRechazado(obra.getIdObra(), val.getIdValorizacion(),
                        comp.getIdComprobante(), reserva.totalPen(), proveedor, proveedor, idOrdenExterna,
                        cap.idCapturaExterna(), reserva.montoUsdEsperado(), "USD", reserva.tipoCambio(),
                        null, null, motivo);
                auditar("PAGO_EXTERNO_RECHAZADO", String.valueOf(comp.getIdComprobante()), "RECHAZADO", motivo);
                throw new PagoRechazadoException(
                        this.intentos.mensajeTrasRechazo(comp, motivo));
            }

            String codigoOp = "EXT-" + cap.idCapturaExterna();
            Pago aprobado = consolidacion.consolidar(obra, val, comp, reserva.totalPen(), proveedor, codigoOp,
                    proveedor, idOrdenExterna, cap.idCapturaExterna(),
                    cap.montoCapturado(), "USD", reserva.tipoCambio(), null, null,
                    "Cobro externo " + reserva.serieNumero() + " (" + cap.idCapturaExterna() + ")");
            auditar("PAGO_EXTERNO_APROBADO", String.valueOf(aprobado.getIdPago()), "EXITO",
                    "Comprobante " + reserva.serieNumero() + " captura " + cap.idCapturaExterna());
            return aprobado;
        });
    }

    private void registrarIncertidumbre(ReservaCaptura reserva, String orden) {
        transaccionPort.ejecutarNueva(() -> {
            auditar("CAPTURA_LEGACY_INCIERTA", String.valueOf(reserva.idComprobante()), "REVISION",
                    "Orden " + orden + "; conservar PENDIENTE_CAPTURA y revisar evidencia antes de resolver.");
            return null;
        });
    }

    private void auditar(String accion, String idEntidad, String resultado, String detalle) {
        if (auditoriaPort != null) {
            auditoriaPort.registrar(AuditoriaEvento.crear(
                    clock, null, accion, "pago", idEntidad, resultado, detalle));
        }
    }
}
