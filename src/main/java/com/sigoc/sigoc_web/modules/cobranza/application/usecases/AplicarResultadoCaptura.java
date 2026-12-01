package com.sigoc.sigoc_web.modules.cobranza.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura;
import com.sigoc.sigoc_web.modules.cobranza.api.spi.ConsultaIntegridadPagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.exceptions.DiscrepanciaCapturaException;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Valorizacion;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TentativaCapturaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ValorizacionPort;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaObrasApi;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura.Estado;
import com.sigoc.sigoc_web.domain.ports.out.*;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.Objects;
/** Participa en la TX corta del llamador. Orden de locks: comprobante, valorizacion, tentativa. */
public final class AplicarResultadoCaptura {
    public record Aplicacion(TentativaCaptura tentativa,Pago pago) {}
    private record Contexto(TentativaCaptura tentativa,Comprobante comprobante,Valorizacion valorizacion,ObraVista obra) {}
    private final TentativaCapturaPort tentativas;
    private final PagoPort pagos;
    private final ComprobantePort comprobantes;
    private final ValorizacionPort valorizaciones;
    private final ConsultaObrasApi obras;
    private final ConsultaIntegridadPagoPort integridad;
    private final ConsolidacionPago consolidacion;
    private final IntentosPago intentos;
    private final AuditoriaEventoPort auditoria;
    private final Clock clock;
    public AplicarResultadoCaptura(TentativaCapturaPort tentativas,PagoPort pagos,ComprobantePort comprobantes,
            ValorizacionPort valorizaciones,ConsultaObrasApi obras,ConsultaIntegridadPagoPort integridad,
            ConsolidacionPago consolidacion,IntentosPago intentos,AuditoriaEventoPort auditoria,Clock clock){
        this.tentativas=Objects.requireNonNull(tentativas);this.pagos=Objects.requireNonNull(pagos);
        this.comprobantes=Objects.requireNonNull(comprobantes);this.valorizaciones=Objects.requireNonNull(valorizaciones);
        this.obras=Objects.requireNonNull(obras);this.integridad=Objects.requireNonNull(integridad);
        this.consolidacion=Objects.requireNonNull(consolidacion);this.intentos=Objects.requireNonNull(intentos);
        this.auditoria=Objects.requireNonNull(auditoria);this.clock=Objects.requireNonNull(clock);
    }
    private Contexto cargar(TentativaCaptura base){
        String id=base.id();
        var c=comprobantes.findByIdParaActualizar(base.idComprobante()).orElseThrow(()->discrepancia("Comprobante ausente."));
        var v=valorizaciones.findByIdParaActualizar(base.idValorizacion()).orElseThrow(()->discrepancia("Valorizacion ausente."));
        var t=tentativas.findByIdParaActualizar(id).orElseThrow(()->discrepancia("Tentativa ausente."));
        var o=obras.findById(t.idObra()).orElseThrow(()->discrepancia("Obra ausente."));
        if(!Objects.equals(base.idComprobante(),t.idComprobante()) || !Objects.equals(base.idValorizacion(),t.idValorizacion())
                || !Objects.equals(c.getIdValorizacion(),t.idValorizacion()) || !Objects.equals(v.getIdObra(),t.idObra())
                || !Objects.equals(c.getSerieNumero(),t.serieNumero()) || !mismoMonto(c.getTotal(),t.totalPen())
                || !c.isActivo() || !v.isActivo()) throw discrepancia("Identidad o snapshot del comprobante alterados.");
        return new Contexto(t,c,v,o);
    }
    public TentativaCaptura comprobarAntesDeResolver(TentativaCaptura referencia){
        var x=cargar(referencia);var t=x.tentativa();
        if(t.estado().terminal()){validarFinal(x);return t;}
        exigirPendiente(x);
        if(t.idPago()!=null || (t.idCapturaExterna()!=null && pagos.findByIdCapturaExterna(t.idCapturaExterna()).isPresent()))
            throw discrepancia("Existe un pago previo sin finalizacion 1:1 de la tentativa.");
        return t;
    }
    public TentativaCaptura observar(TentativaCaptura referencia,ResultadoCaptura resultado,UsuarioSesion actor,String evidencia,String huella){
        var x=cargar(referencia);var t=x.tentativa();
        var r=resultado==null?ResultadoCaptura.desconocido("Respuesta ausente."):resultado;
        if(t.estado().terminal()){
            validarFinal(x);if(r.resultado()!=Resultado.DESCONOCIDO)exigirMismoResultado(t,r);return t;
        }
        exigirPendiente(x);
        Estado nuevo;
        boolean importesValidos=r.montoCapturado()==null || coincideUsd(t,r.montoCapturado());
        boolean monedaValida=r.moneda()==null || "USD".equalsIgnoreCase(r.moneda());
        if(r.resultado()==Resultado.APROBADO && r.idCapturaExterna()!=null && !r.idCapturaExterna().isBlank()
                && r.idCapturaExterna().length()<=80 && r.montoCapturado()!=null && r.montoCapturado().stripTrailingZeros().scale()<=2 && "USD".equalsIgnoreCase(r.moneda()) && importesValidos)
            nuevo=Estado.CONFIRMADA;
        else if(r.resultado()==Resultado.RECHAZADO && importesValidos && monedaValida) nuevo=Estado.RECHAZO_CONFIRMADO;
        else nuevo=Estado.DESCONOCIDA;
        if(t.estado()==Estado.CONFIRMADA || t.estado()==Estado.RECHAZO_CONFIRMADO){
            if(nuevo==Estado.DESCONOCIDA)return t; // Una respuesta tardia incierta no degrada evidencia confirmada.
            if(t.estado()!=nuevo)throw discrepancia("Resultados definitivos contradictorios.");
            exigirMismoResultado(t,r);
        }
        if(nuevo==Estado.CONFIRMADA && pagos.findByIdCapturaExterna(r.idCapturaExterna()).isPresent())
            throw discrepancia("La identidad de captura ya tiene un pago; revisar relacion 1:1.");
        String motivo=nuevo==Estado.DESCONOCIDA && r.resultado()!=Resultado.DESCONOCIDO
                ?"Discrepancia de identidad, importe o moneda del proveedor; escalar a GERENTE.":r.motivo();
        var observada=t.observada(nuevo,nuevo==Estado.DESCONOCIDA?null:r.idCapturaExterna(),
                nuevo==Estado.DESCONOCIDA?null:r.montoCapturado(),nuevo==Estado.DESCONOCIDA?null:r.moneda(),
                limitar(motivo,250),evidencia,huella,actor==null?null:actor.idUsuario(),LocalDateTime.now(clock));
        tentativas.actualizar(observada,t.version());
        auditar(observada,actor,nuevo==Estado.DESCONOCIDA && r.resultado()!=Resultado.DESCONOCIDO?"CAPTURA_ESCALADA_GERENTE":"CAPTURA_RESULTADO_REGISTRADO",
                nuevo==Estado.DESCONOCIDA?"REVISION":"EXITO",motivo);
        return observada;
    }
    public Aplicacion aplicar(TentativaCaptura referencia,UsuarioSesion actor){
        var x=cargar(referencia);var t=x.tentativa();
        if(t.estado().terminal()){
            var pago=validarFinal(x);auditar(t,actor,"CAPTURA_REPLAY_VERIFICADO","EXITO","Relacion 1:1 verificada; sin nueva captura ni asiento.");
            return new Aplicacion(t,pago);
        }
        exigirPendiente(x);
        if(t.estado()!=Estado.CONFIRMADA && t.estado()!=Estado.RECHAZO_CONFIRMADO)return new Aplicacion(t,null);
        Pago pago;boolean aprobada=t.estado()==Estado.CONFIRMADA;
        if(aprobada){
            if(pagos.findByIdCapturaExterna(t.idCapturaExterna()).isPresent())throw discrepancia("Captura previamente registrada sin finalizacion de tentativa.");
            pago=consolidacion.consolidar(x.obra(),x.valorizacion(),x.comprobante(),t.totalPen(),t.proveedor(),"EXT-"+t.idCapturaExterna(),
                    t.proveedor(),t.idOrdenExterna(),t.idCapturaExterna(),t.montoCapturado().setScale(2,java.math.RoundingMode.UNNECESSARY),"USD",t.tipoCambio(),null,null,
                    "Cobro externo "+t.serieNumero()+" ("+t.idCapturaExterna()+")");
        }else{
            x.comprobante().setEstado("EMITIDO");comprobantes.guardar(x.comprobante());
            pago=intentos.registrarIntentoRechazado(t.idObra(),t.idValorizacion(),t.idComprobante(),t.totalPen(),t.proveedor(),t.proveedor(),
                    t.idOrdenExterna(),t.idCapturaExterna(),t.montoUsd(),"USD",t.tipoCambio(),null,null,t.motivo());
        }
        validarPago(t,pago,aprobada);
        var finalizada=t.finalizada(pago.getIdPago(),aprobada,LocalDateTime.now(clock));tentativas.actualizar(finalizada,t.version());
        auditar(finalizada,actor,aprobada?"PAGO_EXTERNO_APROBADO":"PAGO_EXTERNO_RECHAZADO",aprobada?"EXITO":"RECHAZADO","Consolidacion local verificada.");
        return new Aplicacion(finalizada,pago);
    }
    private Pago validarFinal(Contexto x){
        var t=x.tentativa();var p=pagos.findById(t.idPago()).orElseThrow(()->discrepancia("Pago finalizado ausente."));
        boolean aprobada=t.estado()==Estado.CONSOLIDADA;validarPago(t,p,aprobada);
        if(aprobada && (!"PAGADO".equals(x.comprobante().getEstado()) || !x.valorizacion().estaPagada()))
            throw discrepancia("Estados finales de comprobante/valorizacion incompatibles con el pago.");
        return p;
    }
    private void validarPago(TentativaCaptura t,Pago p,boolean aprobado){
        if(p==null || p.getIdPago()==null || !p.isActivo() || !Objects.equals(p.getIdObra(),t.idObra())
                || !Objects.equals(p.getIdComprobante(),t.idComprobante()) || !Objects.equals(p.getIdValorizacion(),t.idValorizacion())
                || !Objects.equals(p.getIdOrdenExterna(),t.idOrdenExterna()) || !Objects.equals(p.getPasarela(),t.proveedor())
                || !Objects.equals(p.getIdCapturaExterna(),t.idCapturaExterna()) || !mismoMonto(p.getMonto(),t.totalPen())
                || !(aprobado?"APROBADO":"RECHAZADO").equals(p.getEstado())) throw discrepancia("Pago y tentativa no mantienen identidad 1:1.");
        var i=integridad.comprobar(p.getIdPago(),p.getIdIngresoGenerado(),t.idObra(),t.totalPen(),t.idCapturaExterna());
        if(aprobado?(i.pagosPorCaptura()!=1 || i.ingresosPorPago()!=1 || !i.enlacesCorrectos()):
                (i.ingresosPorPago()!=0 || p.getIdIngresoGenerado()!=null)) throw discrepancia("Pago e ingreso no mantienen referencias e importe 1:1.");
    }
    private void exigirPendiente(Contexto x){
        if(!"PENDIENTE_CAPTURA".equals(x.comprobante().getEstado()) || x.valorizacion().estaPagada())
            throw discrepancia("Estado local incompatible con una tentativa pendiente.");
    }
    private void exigirMismoResultado(TentativaCaptura t,ResultadoCaptura r){
        boolean aprobada=t.estado()==Estado.CONSOLIDADA || t.estado()==Estado.CONFIRMADA;
        if(r.resultado()!=(aprobada?Resultado.APROBADO:Resultado.RECHAZADO)
                || !Objects.equals(t.idCapturaExterna(),r.idCapturaExterna())
                || (aprobada && (!coincideUsd(t,r.montoCapturado()) || !"USD".equalsIgnoreCase(r.moneda()))))
            throw discrepancia("La respuesta tardia o la evidencia contradice el resultado confirmado.");
    }
    public void verificarResultadoConfirmado(TentativaCaptura t,ResultadoCaptura r){exigirMismoResultado(t,r);}
    private boolean coincideUsd(TentativaCaptura t,BigDecimal monto){return monto!=null && monto.signum()>0 && monto.subtract(t.montoUsd()).abs().compareTo(new BigDecimal("0.02"))<=0;}
    private boolean mismoMonto(BigDecimal a,BigDecimal b){return a!=null && b!=null && a.compareTo(b)==0;}
    private DiscrepanciaCapturaException discrepancia(String razon){return new DiscrepanciaCapturaException(razon+" Mantener reserva y escalar a GERENTE.");}
    public void escalar(String id,UsuarioSesion actor,String motivo,String evidencia,String huella){
        var t=tentativas.findById(id).orElseThrow(()->new ReglaNegocioException("Tentativa ausente; inventariar reserva historica."));
        auditarResolucion(t,actor,"CAPTURA_ESCALADA_GERENTE","REVISION",evidencia,huella,motivo);
    }
    public void auditar(TentativaCaptura t,UsuarioSesion actor,String accion,String resultado,String motivo){
        auditarResolucion(t,actor,accion,resultado,t.evidencia(),t.huellaSha256(),motivo);
    }
    public void auditarResolucion(TentativaCaptura t,UsuarioSesion actor,String accion,String resultado,String evidencia,String huella,String motivo){
        String detalle="orden="+t.idOrdenExterna()+"; version="+t.version()+"; evidencia="+evidencia+"; sha256="+huella+"; "+limitar(motivo,80);
        auditoria.registrar(AuditoriaEvento.crear(clock,actor,accion,"tentativa_captura",t.id(),resultado,limitar(detalle,500)));
    }
    private String limitar(String s,int longitud){return s==null?null:s.substring(0,Math.min(longitud,s.length()));}
}
