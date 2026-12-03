package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ValidacionEvidenciaCaptura;
import com.sigoc.sigoc_web.modules.cobranza.domain.exceptions.DiscrepanciaCapturaException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura;
import com.sigoc.sigoc_web.modules.cobranza.api.RecuperarCapturaUseCase.*;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort.Resultado;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.security.MessageDigest;
import java.util.HexFormat;
import static org.junit.jupiter.api.Assertions.*;
class EvidenciaCapturaTest {
    final byte[] documento="recibo sintetico del proveedor".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    final TentativaCaptura t=TentativaCaptura.reservar(1,2,3,"CV01-1","PROVEEDOR","ORD-1",new BigDecimal("118.00"),new BigDecimal("31.47"),new BigDecimal("3.7500"),LocalDateTime.of(2026,11,30,12,0));
    String huella(){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(documento));}catch(Exception e){throw new AssertionError(e);}}
    Evidencia evidencia(String proveedor,String orden,String captura,String monto,String moneda,ResultadoProveedor resultado){return new Evidencia(proveedor,orden,captura,monto==null?null:new BigDecimal(monto),moneda,resultado,"recibo-001",huella(),documento);}
    @Test void aprobacionVerificadaMantieneSnapshot(){var r=ValidacionEvidenciaCaptura.validar(t,evidencia("PROVEEDOR","ORD-1","CAP-1","31.47","USD",ResultadoProveedor.APROBADO));assertEquals(Resultado.APROBADO,r.resultado());assertEquals(new BigDecimal("31.47"),r.montoCapturado());}
    @ParameterizedTest @CsvSource({"OTRO,ORD-1,CAP-1,31.47,USD","PROVEEDOR,OTRA,CAP-1,31.47,USD","PROVEEDOR,ORD-1,CAP-1,31.00,USD","PROVEEDOR,ORD-1,CAP-1,31.47,EUR","PROVEEDOR,ORD-1,CAP-1,31.471,USD"})
    void discrepanciasNoHabilitanResolucion(String proveedor,String orden,String captura,String monto,String moneda){assertThrows(DiscrepanciaCapturaException.class,()->ValidacionEvidenciaCaptura.validar(t,evidencia(proveedor,orden,captura,monto,moneda,ResultadoProveedor.APROBADO)));}
    @Test void faltaDeCapturaAprobadaSeEscala(){assertThrows(DiscrepanciaCapturaException.class,()->ValidacionEvidenciaCaptura.validar(t,evidencia("PROVEEDOR","ORD-1",null,"31.47","USD",ResultadoProveedor.APROBADO)));}
    @Test void desconocidoNoEsRechazo(){assertEquals(Resultado.DESCONOCIDO,ValidacionEvidenciaCaptura.validar(t,evidencia("PROVEEDOR","ORD-1",null,null,null,ResultadoProveedor.DESCONOCIDO)).resultado());}
    @Test void rechazoConfirmadoRequiereMetadatosComprobados(){assertEquals(Resultado.RECHAZADO,ValidacionEvidenciaCaptura.validar(t,evidencia("PROVEEDOR","ORD-1",null,"31.47","USD",ResultadoProveedor.RECHAZADO)).resultado());assertThrows(DiscrepanciaCapturaException.class,()->ValidacionEvidenciaCaptura.validar(t,evidencia("PROVEEDOR","ORD-1",null,null,null,ResultadoProveedor.RECHAZADO)));}
    @ParameterizedTest @ValueSource(strings={"","abc","zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz","0000000000000000000000000000000000000000000000000000000000000000"})
    void huellaInvalidaONoCorrespondienteSeRechaza(String hash){var e=new Evidencia("PROVEEDOR","ORD-1","CAP-1",new BigDecimal("31.47"),"USD",ResultadoProveedor.APROBADO,"recibo",hash,documento);assertThrows(ReglaNegocioException.class,()->ValidacionEvidenciaCaptura.validar(t,e));}
    @Test void documentoNoPuedeMutarDespuesDeValidarse(){byte[] bytes=documento.clone();var e=new Evidencia("PROVEEDOR","ORD-1","CAP-1",new BigDecimal("31.47"),"USD",ResultadoProveedor.APROBADO,"recibo",huella(),bytes);bytes[0]=0;e.documentoProveedor()[0]=0;assertEquals(Resultado.APROBADO,ValidacionEvidenciaCaptura.validar(t,e).resultado());}
}
