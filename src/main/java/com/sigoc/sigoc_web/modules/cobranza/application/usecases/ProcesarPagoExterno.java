package com.sigoc.sigoc_web.modules.cobranza.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.exceptions.DiscrepanciaCapturaException;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TentativaCapturaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TipoCambioPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TransaccionPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.PagoRechazadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoExternoUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort.ResultadoCaptura;
import com.sigoc.sigoc_web.modules.cobranza.domain.services.CotizacionCobro;
import java.time.*;
import java.math.BigDecimal;
import java.util.Objects;
/** Reserva durable -> HTTP con TX suspendida -> observacion durable -> consolidacion atomica. */
public final class ProcesarPagoExterno implements ProcesarPagoExternoUseCase {
    private record Reserva(TentativaCaptura tentativa,boolean nueva) {}
    private final ConsultaEnlacePagable enlaces;
    private final ComprobantePort comprobantes;
    private final TipoCambioPort cotizaciones;
    private final PasarelaPagoExternaPort pasarela;
    private final TentativaCapturaPort tentativas;
    private final TransaccionPort transacciones;
    private final AplicarResultadoCaptura aplicador;
    private final IntentosPago intentos;
    private final Clock clock;
    private final boolean capturasHabilitadas;
    public ProcesarPagoExterno(ConsultaEnlacePagable enlaces,ComprobantePort comprobantes,TipoCambioPort cotizaciones,
            PasarelaPagoExternaPort pasarela,TentativaCapturaPort tentativas,TransaccionPort transacciones,
            AplicarResultadoCaptura aplicador,IntentosPago intentos,Clock clock,boolean capturasHabilitadas){
        this.transacciones=Objects.requireNonNull(transacciones,"TransaccionPort es obligatorio");
        this.capturasHabilitadas=capturasHabilitadas;
        this.enlaces=Objects.requireNonNull(enlaces);this.comprobantes=comprobantes;this.cotizaciones=cotizaciones;this.pasarela=pasarela;
        this.tentativas=Objects.requireNonNull(tentativas);this.aplicador=aplicador;this.intentos=intentos;this.clock=clock;
    }
    public OrdenPagoExterno crearOrdenPublica(String codigo,String retorno,String cancelar){
        exigirNuevasCapturas();
        tentativas.verificarEsquema();
        var ctx=enlaces.validar(codigo,false);BigDecimal tc=CotizacionCobro.valor(cotizaciones);
        BigDecimal usd=CotizacionCobro.aUsd(ctx.comprobante().getTotal(),tc);
        var orden=transacciones.ejecutarSinTransaccion(()->pasarela.crearOrden(usd,"USD",ctx.comprobante().getSerieNumero(),
                "SIGOC "+ctx.comprobante().getSerieNumero()+" - "+ctx.obra().getNombre(),retorno,cancelar));
        return new OrdenPagoExterno(orden.idOrdenExterna(),orden.approvalUrl(),ctx.comprobante().getTotal(),usd,tc);
    }
    public Pago capturarPublico(String codigo,String orden){
        com.sigoc.sigoc_web.modules.cobranza.domain.services.IdentidadOrdenExterna.validar(orden);
        tentativas.verificarEsquema();String idOrden=orden.trim();String proveedor=pasarela.nombreProveedor();
        var registrada=tentativas.findByOrden(proveedor,idOrden);
        if(registrada.isEmpty())exigirNuevasCapturas();
        var previo=enlaces.consultar(codigo);
        enlaces.exigirVigenciaPublica(previo, true);
        final BigDecimal montoAcreditado;
        if(registrada.isEmpty()) {
            var contexto=enlaces.validar(codigo,false);
            var usd=CotizacionCobro.aUsd(contexto.comprobante().getTotal(),CotizacionCobro.valor(cotizaciones));
            montoAcreditado=usd;
            transacciones.ejecutarSinTransaccion(()->{
                pasarela.verificarVinculoOrden(idOrden,contexto.comprobante().getSerieNumero(),usd);return null;
            });
        } else montoAcreditado=null;
        var reserva=transacciones.ejecutarNueva(()->{
            var comp=enlaces.consultar(codigo);
            enlaces.exigirVigenciaPublica(comp, true);
            var existente=tentativas.findByOrden(proveedor,idOrden);
            if(existente.isPresent()){
                if(!Objects.equals(existente.get().idComprobante(),comp.getIdComprobante()))
                    throw new DiscrepanciaCapturaException("La orden no corresponde al comprobante; escalar a GERENTE.");
                return new Reserva(existente.get(),false);
            }
            var ctx=enlaces.validar(codigo,true);var c=ctx.comprobante();
            if(tentativas.findAbiertaByComprobante(c.getIdComprobante()).isPresent())throw revision();
            BigDecimal tc=CotizacionCobro.valor(cotizaciones);BigDecimal usd=CotizacionCobro.aUsd(c.getTotal(),tc);
            if(montoAcreditado!=null && usd.compareTo(montoAcreditado)!=0)
                throw new ReglaNegocioException("La cotización cambió; genera y aprueba una nueva orden antes de cobrar.");
            var t=TentativaCaptura.reservar(c.getIdComprobante(),ctx.valorizacion().getIdValorizacion(),ctx.obra().getIdObra(),
                    c.getSerieNumero(),proveedor,idOrden,c.getTotal(),usd,tc,LocalDateTime.now(clock));
            c.setEstado("PENDIENTE_CAPTURA");comprobantes.guardar(c);tentativas.insertar(t);
            aplicador.auditar(t,null,"CAPTURA_RESERVADA","EXITO","Reserva persistida antes del I/O externo.");
            return new Reserva(t,true);
        });
        String id=reserva.tentativa().id();
        try{
            if(reserva.nueva()){
                ResultadoCaptura resultado;
                try {resultado=transacciones.ejecutarSinTransaccion(()->pasarela.capturarOrden(idOrden));}
                catch(RuntimeException ex){resultado=ResultadoCaptura.desconocido("Fallo tecnico sin resultado confirmado; mantener reserva.");}
                ResultadoCaptura observado=resultado;
                transacciones.ejecutarNueva(()->aplicador.observar(reserva.tentativa(),observado,null,null,null));
            }
            var aplicacion=transacciones.ejecutarNueva(()->aplicador.aplicar(reserva.tentativa(),null));
            if(aplicacion.tentativa().estado()==TentativaCaptura.Estado.CONSOLIDADA)return aplicacion.pago();
            if(aplicacion.tentativa().estado()==TentativaCaptura.Estado.RECHAZADA){
                var comp=comprobantes.findById(aplicacion.tentativa().idComprobante()).orElseThrow();
                throw new PagoRechazadoException(intentos.mensajeTrasRechazo(comp,aplicacion.tentativa().motivo()));
            }
            throw revision();
        }catch(DiscrepanciaCapturaException ex){
            transacciones.ejecutarNueva(()->{aplicador.escalar(id,null,ex.getMessage(),null,null);return null;});throw ex;
        }
    }
    private void exigirNuevasCapturas(){
        if(!capturasHabilitadas)throw new ReglaNegocioException("Las nuevas capturas externas estan suspendidas para conciliacion.");
    }
    private ReglaNegocioException revision(){return new ReglaNegocioException("El comprobante se encuentra en proceso de cobro; resultado en revision. No repetir la captura.");}
}
