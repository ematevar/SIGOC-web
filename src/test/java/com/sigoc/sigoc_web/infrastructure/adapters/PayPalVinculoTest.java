package com.sigoc.sigoc_web.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters.PayPalSandboxAdapter;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

/** HTTP local sintético; no usa cuentas ni endpoints reales de PayPal. */
class PayPalVinculoTest {
    HttpServer server;
    ExecutorService pool;
    String estado="APPROVED",referencia="CV01-1",importe="10.00",id="ORD-1",firma;
    String creacion;
    AtomicInteger capturas=new AtomicInteger();
    @BeforeEach void iniciar() throws Exception {
        var mac=javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec("secret-sintetico".getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
        firma=java.util.HexFormat.of().formatHex(mac.doFinal("SIGOC-ORDER-v1|CV01-1|USD|10.00".getBytes(StandardCharsets.UTF_8)));
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);pool=Executors.newFixedThreadPool(2);server.setExecutor(pool);
        server.createContext("/",e->{
            try{
                String body=new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);
                String ruta=e.getRequestURI().getPath();String respuesta;
                if(ruta.equals("/v1/oauth2/token"))respuesta="{\"access_token\":\"token-sintetico\"}";
                else if(ruta.endsWith("/capture")){capturas.incrementAndGet();respuesta="{}";}
                else if(ruta.equals("/v2/checkout/orders")){creacion=body;respuesta="{\"id\":\"ORD-1\",\"status\":\"CREATED\",\"links\":[]}";}
                else respuesta="{\"id\":\""+id+"\",\"status\":\""+estado+"\",\"purchase_units\":[{\"reference_id\":\""+referencia+"\",\"custom_id\":\""+firma+"\",\"amount\":{\"value\":\""+importe+"\",\"currency_code\":\"USD\"}}]}";
                byte[] data=respuesta.getBytes(StandardCharsets.UTF_8);e.getResponseHeaders().set("Content-Type","application/json");
                e.sendResponseHeaders(200,data.length);e.getResponseBody().write(data);
            }finally{e.close();}
        });server.start();
    }
    @AfterEach void cerrar() throws Exception {server.stop(0);pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    PayPalSandboxAdapter adapter(){return new PayPalSandboxAdapter("http://127.0.0.1:"+server.getAddress().getPort(),"id-sintetico","secret-sintetico",3);}
    @Test void creacionPersisteReferenciaFirmadaEnLaOrdenDelProveedor(){
        adapter().crearOrden(BigDecimal.TEN,"USD","CV01-1","Prueba","https://sigoc.example/ok","https://sigoc.example/cancel");
        assertTrue(creacion.contains(firma));assertTrue(creacion.contains("custom_id"));assertTrue(creacion.contains("CV01-1"));
    }
    @Test void ordenFirmadaAprobadaEsAcreditadaSinCapturar(){
        assertDoesNotThrow(()->adapter().verificarVinculoOrden("ORD-1","CV01-1",BigDecimal.TEN));assertEquals(0,capturas.get());
    }
    @ParameterizedTest @ValueSource(strings={"referencia","firma","importe","id","sin-aprobar"})
    void ordenAjenaManipuladaOCreadaSinAprobacionNoHabilitaCaptura(String fallo){
        switch(fallo){case "referencia"->referencia="CV01-OTRA";case "firma"->firma="0".repeat(64);case "importe"->importe="11.00";case "id"->id="ORD-OTRA";default->estado="CREATED";}
        assertThrows(ReglaNegocioException.class,()->adapter().verificarVinculoOrden("ORD-1","CV01-1",BigDecimal.TEN));
        assertEquals(0,capturas.get());
    }
}
