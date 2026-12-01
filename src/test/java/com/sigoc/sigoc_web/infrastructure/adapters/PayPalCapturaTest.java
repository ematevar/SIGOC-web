package com.sigoc.sigoc_web.infrastructure.adapters;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters.PayPalSandboxAdapter;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort.Resultado;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
class PayPalCapturaTest {
    HttpServer server;ExecutorService executor;String respuesta;int codigo=201;boolean demora;java.util.concurrent.atomic.AtomicInteger capturas=new java.util.concurrent.atomic.AtomicInteger();String idempotencia;
    @BeforeEach void iniciar() throws Exception {
        respuesta=respuesta("ORD","COMPLETED","31.47");
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);executor=Executors.newCachedThreadPool();server.setExecutor(executor);
        server.createContext("/",e->{
            try{
                e.getRequestBody().readAllBytes();
                boolean token=e.getRequestURI().getPath().equals("/v1/oauth2/token");
                if(!token){capturas.incrementAndGet();idempotencia=e.getRequestHeaders().getFirst("PayPal-Request-Id");}
                if(!token && demora)Thread.sleep(5000);
                byte[] b=(token?"{\"access_token\":\"test-token\"}":respuesta).getBytes(StandardCharsets.UTF_8);
                e.getResponseHeaders().set("Content-Type","application/json");e.sendResponseHeaders(token?200:codigo,b.length);e.getResponseBody().write(b);
            }catch(InterruptedException ex){Thread.currentThread().interrupt();}finally{e.close();}
        });server.start();
    }
    @AfterEach void cerrar() throws Exception {server.stop(0);executor.shutdownNow();assertTrue(executor.awaitTermination(5,TimeUnit.SECONDS));}
    String respuesta(String orden,String estado,String monto){return "{\"id\":\""+orden+"\",\"status\":\"COMPLETED\",\"purchase_units\":[{\"payments\":{\"captures\":[{\"id\":\"CAP\",\"status\":\""+estado+"\",\"amount\":{\"value\":\""+monto+"\",\"currency_code\":\"USD\"}}]}}]}";}
    PayPalSandboxAdapter adapter(){return new PayPalSandboxAdapter("http://127.0.0.1:"+server.getAddress().getPort(),"prueba","prueba",3);}
    @Test void aprobacionRequiereCapturaCompletaYCorrelacion(){var r=adapter().capturarOrden("ORD");assertTrue(r.aprobado());assertEquals(Resultado.APROBADO,r.resultado());assertEquals("CAP",r.idCapturaExterna());assertEquals(36,idempotencia.length());assertEquals(1,capturas.get());}
    @ParameterizedTest @ValueSource(strings={"DECLINED","FAILED"}) void rechazoFirmeNoSeConfundeConOrdenCompletada(String estado){respuesta=respuesta("ORD",estado,"31.47");assertEquals(Resultado.RECHAZADO,adapter().capturarOrden("ORD").resultado());}
    @ParameterizedTest @ValueSource(strings={"PENDING","REFUNDED","PARTIALLY_REFUNDED"}) void noDefinitivoParaEstaConsolidacionQuedaDesconocido(String estado){respuesta=respuesta("ORD",estado,"31.47");assertEquals(Resultado.DESCONOCIDO,adapter().capturarOrden("ORD").resultado());}
    @Test void respuestaDeOtraOrdenQuedaDesconocida(){respuesta=respuesta("OTRA","COMPLETED","31.47");assertEquals(Resultado.DESCONOCIDO,adapter().capturarOrden("ORD").resultado());}
    @Test void importeInvalidoQuedaDesconocido(){respuesta=respuesta("ORD","COMPLETED","invalido");assertEquals(Resultado.DESCONOCIDO,adapter().capturarOrden("ORD").resultado());}
    @Test void respuestaVaciaQuedaDesconocida(){respuesta="{}";assertEquals(Resultado.DESCONOCIDO,adapter().capturarOrden("ORD").resultado());}
    @Test void errorHttpQuedaDesconocido(){codigo=500;assertEquals(Resultado.DESCONOCIDO,adapter().capturarOrden("ORD").resultado());}
    @Test void timeoutQuedaDesconocidoSinReintentoAutomatico(){demora=true;assertEquals(Resultado.DESCONOCIDO,adapter().capturarOrden("ORD").resultado());assertEquals(1,capturas.get());}
}
