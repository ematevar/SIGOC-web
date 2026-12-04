package com.sigoc.sigoc_web.fixtures;

import com.sigoc.sigoc_web.modules.cobranza.application.usecases.*;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.*;
import com.sigoc.sigoc_web.modules.cobranza.api.spi.ConsultaIntegridadPagoPort;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaObrasApi;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.IngresoPort;
import java.time.Clock;
import com.sigoc.sigoc_web.modules.finanzas.application.usecases.RegistrarFinanzasPorOrigen;
import java.util.*;

/** Dobles unitarios explícitos: las garantías de bloqueo/rollback se comprueban con MySQL. */
public final class CapturaExternaPrueba {
    private CapturaExternaPrueba() {}
    public static ProcesarPagoExterno crear(PagoPort pagos,ConsultaObrasApi obras,ValorizacionPort vals,
            ComprobantePort comprobantes,TipoCambioPort cotizaciones,PasarelaPagoExternaPort proveedor,
            TransaccionPort transacciones,Clock clock,IngresoPort ingresos) {
        var tentativas = new Tentativas();
        var intentos = new IntentosPago(pagos,clock,72);
        var enlaces = new ConsultaEnlacePagable(comprobantes,vals,obras,clock,intentos);
        var consolidacion = new ConsolidacionPago(pagos,new RegistrarFinanzasPorOrigen(ingresos,null),comprobantes,vals,clock);
        ConsultaIntegridadPagoPort integridad = (idPago,idIngreso,idObra,monto,captura) -> {
            var movimientos = ingresos.findAllActivos().stream().filter(i -> Objects.equals(i.getIdPago(),idPago)).toList();
            long coincidentes = pagos.findAllActivos().stream().filter(p -> Objects.equals(p.getIdCapturaExterna(),captura)).count();
            boolean correctos = movimientos.size()==1 && Objects.equals(movimientos.getFirst().getIdIngreso(),idIngreso)
                    && Objects.equals(movimientos.getFirst().getIdObra(),idObra) && movimientos.getFirst().getMonto().compareTo(monto)==0;
            return new ConsultaIntegridadPagoPort.Informe(coincidentes,movimientos.size(),correctos);
        };
        var aplicador = new AplicarResultadoCaptura(tentativas,pagos,comprobantes,vals,obras,integridad,
                consolidacion,intentos,org.mockito.Mockito.mock(com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort.class),clock);
        return new ProcesarPagoExterno(enlaces,comprobantes,cotizaciones,proveedor,tentativas,transacciones,aplicador,intentos,clock,true);
    }
    private static final class Tentativas implements TentativaCapturaPort {
        private final Map<String,TentativaCaptura> datos=new LinkedHashMap<>();
        public void verificarEsquema(){}
        public synchronized Optional<TentativaCaptura> findById(String id){return Optional.ofNullable(datos.get(id));}
        public Optional<TentativaCaptura> findByIdParaActualizar(String id){return findById(id);}
        public synchronized Optional<TentativaCaptura> findByOrden(String proveedor,String orden){
            return datos.values().stream().filter(t -> t.proveedor().equals(proveedor)&&t.idOrdenExterna().equals(orden)).findFirst();
        }
        public synchronized Optional<TentativaCaptura> findAbiertaByComprobante(Integer id){
            return datos.values().stream().filter(t -> Objects.equals(t.idComprobante(),id)&&!t.estado().terminal()).findFirst();
        }
        public synchronized List<TentativaCaptura> pendientes(){return datos.values().stream().filter(t -> !t.estado().terminal()).toList();}
        public synchronized void insertar(TentativaCaptura t){
            if(findByOrden(t.proveedor(),t.idOrdenExterna()).isPresent()||findAbiertaByComprobante(t.idComprobante()).isPresent())
                throw new IllegalStateException("Tentativa duplicada en doble unitario");
            datos.put(t.id(),t);
        }
        public synchronized void actualizar(TentativaCaptura t,long anterior){
            if(datos.get(t.id()).version()!=anterior)throw new IllegalStateException("Version concurrente en doble unitario");
            datos.put(t.id(),t);
        }
    }
}
