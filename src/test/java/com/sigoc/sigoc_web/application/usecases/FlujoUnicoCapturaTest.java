package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.bootstrap.CasosUsoConfig;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TentativaCapturaPort;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FlujoUnicoCapturaTest {
 @Test void arranqueSiempreExigeEsquemaDeTentativas() throws Exception {
  var t=mock(TentativaCapturaPort.class);
  new CasosUsoConfig().verificarEsquemaCapturas(t,new MockEnvironment()).run(new org.springframework.boot.DefaultApplicationArguments(new String[0]));
  verify(t).verificarEsquema();
 }
 @Test void esquemaInvalidoImpideArranque() {
  var t=mock(TentativaCapturaPort.class);doThrow(new IllegalStateException("Falta indice unico")).when(t).verificarEsquema();
  assertThrows(IllegalStateException.class,()->new CasosUsoConfig().verificarEsquemaCapturas(t,new MockEnvironment()).run(new org.springframework.boot.DefaultApplicationArguments(new String[0])));
 }
 @Test void selectorRetiradoFallaEnLugarDeIgnorarUnaConfiguracionObsoleta() {
  var t=mock(TentativaCapturaPort.class);
  var e=new MockEnvironment().withProperty("sigoc.pago.modo-captura","DURABLE");
  assertThrows(IllegalStateException.class,()->new CasosUsoConfig().verificarEsquemaCapturas(t,e).run(new org.springframework.boot.DefaultApplicationArguments(new String[0])));
  verifyNoInteractions(t);
 }
}
