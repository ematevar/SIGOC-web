package com.sigoc.sigoc_web.modules.cobranza.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.domain.exceptions.DiscrepanciaCapturaException;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TentativaCapturaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TransaccionPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura.Estado;
import com.sigoc.sigoc_web.modules.cobranza.api.RecuperarCapturaUseCase;
import com.sigoc.sigoc_web.domain.ports.out.*;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;
import java.util.*;
/** Resolucion supervisada sin dependencia de pasarela: jamas recaptura para consultar. */
public final class RecuperarCaptura implements RecuperarCapturaUseCase {
    private final TentativaCapturaPort tentativas;
    private final ComprobantePort comprobantes;
    private final TransaccionPort transacciones;
    private final AplicarResultadoCaptura aplicador;
    public RecuperarCaptura(TentativaCapturaPort tentativas,ComprobantePort comprobantes,
            TransaccionPort transacciones,AplicarResultadoCaptura aplicador){
        this.tentativas=tentativas;this.comprobantes=comprobantes;this.transacciones=transacciones;this.aplicador=aplicador;
    }
    private void autorizar(UsuarioSesion actor){
        PoliticaAcceso.verificar(actor,PoliticaAcceso.Permiso.PROCESAR_PAGO);
        if(actor.idUsuario()==null || actor.idUsuario()<=0)throw new ReglaNegocioException("La resolucion requiere una sesion de operador identificada.");
    }
    public List<Pendiente> pendientes(UsuarioSesion actor){
        autorizar(actor);
        return transacciones.ejecutarNueva(()->{
            var lista=new ArrayList<Pendiente>();var conocidas=new HashSet<Integer>();
            if(tentativas.disponible())for(var t:tentativas.pendientes()){
                conocidas.add(t.idComprobante());lista.add(new Pendiente(t.id(),t.idComprobante(),t.serieNumero(),t.proveedor(),t.idOrdenExterna(),
                        t.estado().name(),t.version(),t.totalPen(),t.montoUsd(),t.tipoCambio(),t.actualizada()));
            }
            for(var c:comprobantes.findAllActivos())if("PENDIENTE_CAPTURA".equals(c.getEstado()) && !conocidas.contains(c.getIdComprobante()))
                lista.add(new Pendiente(null,c.getIdComprobante(),c.getSerieNumero(),null,null,"HISTORICA_SIN_CORRELACION",0,c.getTotal(),null,null,null));
            return List.copyOf(lista);
        });
    }
    public Resolucion resolver(UsuarioSesion actor,String id,long version,Evidencia evidencia){
        autorizar(actor);
        if(id==null || id.isBlank() || id.length()>36 || version<0)throw new ReglaNegocioException("Identidad o version de tentativa invalida; no inventar correlaciones historicas.");
        tentativas.verificarEsquema();
        // Leer solo la identidad inmutable antes de la TX evita fijar un snapshot RR antes del lock.
        var referencia=transacciones.ejecutarSinTransaccion(()->tentativas.findById(id)
                .orElseThrow(()->new ReglaNegocioException("La tentativa no existe; inventariar la reserva historica.")));
        try{
            // La evidencia confirmada se hace durable antes de intentar el asiento financiero.
            transacciones.ejecutarNueva(()->{
                var t=aplicador.comprobarAntesDeResolver(referencia);
                var resultado=ValidacionEvidenciaCaptura.validar(t,evidencia);
                boolean confirmada=t.estado()==Estado.CONFIRMADA || t.estado()==Estado.RECHAZO_CONFIRMADO;
                if(version>t.version() || (version!=t.version() && !confirmada && !t.estado().terminal()))
                    throw new ReglaNegocioException("La version cambio: vuelve a comprobar estado e idempotencia.");
                if(version!=t.version())aplicador.verificarResultadoConfirmado(t,resultado);
                var observada=aplicador.observar(referencia,resultado,actor,evidencia.referencia(),evidencia.huellaSha256());
                aplicador.auditarResolucion(observada,actor,"CAPTURA_EVIDENCIA_VERIFICADA","EXITO",evidencia.referencia(),evidencia.huellaSha256(),"Manifiesto y huella de documento verificados.");
                return observada;
            });
            return transacciones.ejecutarNueva(()->{
                var a=aplicador.aplicar(referencia,actor);var t=a.tentativa();
                aplicador.auditarResolucion(t,actor,"CAPTURA_RESOLUCION_SUPERVISADA",t.estado().terminal()?"EXITO":"REVISION",evidencia.referencia(),evidencia.huellaSha256(),"Estado e integridad 1:1 comprobados.");
                return new Resolucion(t.id(),t.estado().name(),t.version(),t.idPago());
            });
        }catch(DiscrepanciaCapturaException ex){registrarFallo(actor,id,evidencia,ex,true);throw ex;}
        catch(ReglaNegocioException ex){registrarFallo(actor,id,evidencia,ex,false);throw ex;}
    }
    private void registrarFallo(UsuarioSesion actor,String id,Evidencia e,RuntimeException original,boolean escalar){
        try{
            transacciones.ejecutarNueva(()->{
                var t=tentativas.findById(id);
                if(t.isPresent()){
                    String ref=e==null?null:e.referencia();String hash=e==null?null:e.huellaSha256();
                    if(escalar)aplicador.escalar(id,actor,original.getMessage(),ref,hash);
                    else aplicador.auditarResolucion(t.get(),actor,"CAPTURA_RESOLUCION_RECHAZADA","REVISION",ref,hash,original.getMessage());
                }
                return null;
            });
        }catch(RuntimeException falloAuditoria){
            original.addSuppressed(falloAuditoria);throw new IllegalStateException("No se pudo registrar la auditoria; mantener la operacion pendiente.",original);
        }
    }
}
