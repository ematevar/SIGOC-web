package com.sigoc.sigoc_web.domain.models;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
class ResultadoCapturaTest {
    @Test void desconocidoNoEsRechazoDefinitivo(){var r=ResultadoCaptura.desconocido("timeout");assertFalse(r.aprobado());assertEquals(Resultado.DESCONOCIDO,r.resultado());assertNull(r.idCapturaExterna());}
    @Test void resultadoDefinitivoExistenteMantieneSuContrato(){assertEquals(Resultado.APROBADO,new ResultadoCaptura(true,"CAP",BigDecimal.ONE,"USD","OK").resultado());assertEquals(Resultado.RECHAZADO,new ResultadoCaptura(false,null,null,null,"DECLINED").resultado());}
    @Test void banderaYResultadoNoPuedenContradecirse(){assertThrows(IllegalArgumentException.class,()->new ResultadoCaptura(true,"CAP",BigDecimal.ONE,"USD","OK",Resultado.DESCONOCIDO));}
}
