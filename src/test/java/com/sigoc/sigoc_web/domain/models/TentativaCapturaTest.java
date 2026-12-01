package com.sigoc.sigoc_web.domain.models;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;
class TentativaCapturaTest {
    final LocalDateTime ahora=LocalDateTime.of(2026,11,30,12,0);
    TentativaCaptura reserva(){return TentativaCaptura.reservar(1,2,3,"CV01-1","PROVEEDOR","ORDEN",new BigDecimal("118.00"),new BigDecimal("31.47"),new BigDecimal("3.7500"),ahora);}
    @Test void reservaTieneIdentidadYVersionInicial(){var t=reserva();assertNotNull(java.util.UUID.fromString(t.id()));assertEquals(0,t.version());assertEquals(TentativaCaptura.Estado.RESERVADA,t.estado());assertNull(t.idPago());}
    @Test void observacionConservaSnapshotEIncrementaVersion(){var t=reserva();var o=t.observada(TentativaCaptura.Estado.CONFIRMADA,"CAP",new BigDecimal("31.47"),"USD","COMPLETED",null,null,null,ahora.plusMinutes(1));assertEquals(t.id(),o.id());assertEquals(t.totalPen(),o.totalPen());assertEquals(t.montoUsd(),o.montoUsd());assertEquals(t.tipoCambio(),o.tipoCambio());assertEquals(1,o.version());}
    @Test void reservaNoSePuedeFinalizarSinResultadoConfirmado(){assertThrows(IllegalStateException.class,()->reserva().finalizada(1,true,ahora));}
    @Test void resultadoFinalNoSeDegradaNiCambiaDeIdentidad(){var t=reserva().observada(TentativaCaptura.Estado.CONFIRMADA,"CAP",new BigDecimal("31.47"),"USD","COMPLETED",null,null,null,ahora).finalizada(7,true,ahora);assertEquals(7,t.idPago());assertEquals(2,t.version());assertThrows(IllegalStateException.class,()->t.observada(TentativaCaptura.Estado.DESCONOCIDA,null,null,null,"timeout",null,null,null,ahora));}
}
