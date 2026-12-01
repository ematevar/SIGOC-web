package com.sigoc.sigoc_web.modules.cobranza.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TentativaCapturaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoExternoUseCase;
import com.sigoc.sigoc_web.domain.ports.out.*;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
/** Una sola ruta activa. LEGACY no puede reprocesar ordenes que ya tienen tentativa durable. */
public final class CapturaExternaConmutada implements ProcesarPagoExternoUseCase {
    public enum Modo { LEGACY, DURABLE, SUSPENDIDA }
    private final Modo modo;
    private final ProcesarPagoExternoUseCase legacy;
    private final ProcesarPagoExternoUseCase durable;
    private final TentativaCapturaPort tentativas;
    private final PasarelaPagoExternaPort pasarela;
    public CapturaExternaConmutada(Modo modo,ProcesarPagoExternoUseCase legacy,ProcesarPagoExternoUseCase durable,
            TentativaCapturaPort tentativas,PasarelaPagoExternaPort pasarela){
        this.modo=modo;this.legacy=legacy;this.durable=durable;this.tentativas=tentativas;this.pasarela=pasarela;
    }
    private ProcesarPagoExternoUseCase activo(){
        if(modo==Modo.SUSPENDIDA)throw new ReglaNegocioException("Las capturas externas estan suspendidas para conciliacion.");
        return modo==Modo.DURABLE?durable:legacy;
    }
    public OrdenPagoExterno crearOrdenPublica(String codigo,String retorno,String cancelar){return activo().crearOrdenPublica(codigo,retorno,cancelar);}
    public Pago capturarPublico(String codigo,String orden){
        var actual=activo();
        if(modo==Modo.LEGACY && orden!=null && tentativas.disponible()
                && tentativas.findByOrden(pasarela.nombreProveedor(),orden.trim()).isPresent())
            throw new ReglaNegocioException("La orden tiene una tentativa durable; mantener reserva y resolver con el binario compatible.");
        return actual.capturarPublico(codigo,orden);
    }
}
