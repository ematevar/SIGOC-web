package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.modules.cobranza.api.RecuperarCapturaUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoExternoUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TentativaCapturaPort;
import com.sigoc.sigoc_web.modules.finanzas.api.RegistroFinancieroPorOrigen;
import com.sigoc.sigoc_web.SigocWebApplication;
import com.sigoc.sigoc_web.domain.models.*;
import org.springframework.boot.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.math.BigDecimal;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
/** Proceso hijo real. La BD y la prueba del cargo viven fuera de este proceso. */
public class CapturaProcesoProbe {
    static String fase(){return System.getenv("PROBE_FASE");}
    public static void main(String[] args){
        System.setProperty("spring.devtools.restart.enabled","false");
        try(var contexto=new SpringApplicationBuilder(SigocWebApplication.class,FalloConfig.class).web(WebApplicationType.NONE).run(
                "--spring.flyway.url="+System.getenv("PROBE_JDBC_URL"),
                "--spring.flyway.user="+System.getenv("PROBE_JDBC_USER"),
                "--spring.flyway.password="+System.getenv("SPRING_DATASOURCE_PASSWORD"),
                "--spring.datasource.url="+System.getenv("PROBE_JDBC_URL"),
                "--spring.datasource.username="+System.getenv("PROBE_JDBC_USER"),
                "--spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
                "--spring.jpa.database-platform=org.hibernate.dialect.MySQLDialect",
                "--spring.jpa.hibernate.ddl-auto=validate","--spring.sql.init.mode=never",
                "--sigoc.pago.modo-captura=DURABLE","--spring.main.banner-mode=off","--logging.level.root=WARN")){
            if("RECUPERAR".equals(fase())){
                var t=contexto.getBean(TentativaCapturaPort.class).findByOrden("PROVEEDOR","ORD-1").orElseThrow();
                byte[] doc=Files.readAllBytes(Path.of(System.getenv("PROBE_EVIDENCIA")));
                boolean aprobado="APROBADO".equals(System.getenv("PROBE_RESULTADO"));
                var e=new RecuperarCapturaUseCase.Evidencia("PROVEEDOR","ORD-1",aprobado?"CAP-PROCESO":null,
                        new BigDecimal("31.47"),"USD",aprobado?RecuperarCapturaUseCase.ResultadoProveedor.APROBADO:RecuperarCapturaUseCase.ResultadoProveedor.DESCONOCIDO,
                        "recibo-proveedor-proceso",System.getenv("PROBE_HUELLA"),doc);
                var r=contexto.getBean(RecuperarCapturaUseCase.class).resolver(new UsuarioSesion(4,"cont","Contador",RolSistema.CONTADOR,false),t.id(),t.version(),e);
                System.out.println("RECOVERY_RESULT="+r.estado()+":"+r.idPago());
            }else{
                contexto.getBean(ProcesarPagoExternoUseCase.class).capturarPublico("fase0-codigo","ORD-1");
                if("COMMIT".equals(fase()))Runtime.getRuntime().halt(74);
                throw new AssertionError("No se alcanzo la frontera de caida: "+fase());
            }
        }catch(Throwable ex){ex.printStackTrace();System.exit(99);}
    }
    @TestConfiguration(proxyBeanMethods=false)
    static class FalloConfig {
        @Bean @Primary PasarelaPagoExternaPort pasarelaProceso(){return new PasarelaPagoExternaPort(){
        @Override public void verificarVinculoOrden(String orden,String referencia,java.math.BigDecimal monto) {}
            public boolean estaHabilitada(){return true;}
            public String nombreProveedor(){return "PROVEEDOR";}
            public OrdenExterna crearOrden(BigDecimal monto,String moneda,String ref,String descripcion,String retorno,String cancelar){throw new AssertionError("Orden no esperada.");}
            public ResultadoCaptura capturarOrden(String orden){
                if(TransactionSynchronizationManager.isActualTransactionActive())throw new AssertionError("HTTP dentro de TX.");
                if("RECUPERAR".equals(fase()))throw new AssertionError("La recuperacion no debe recapturar.");
                if("RESERVA".equals(fase()))Runtime.getRuntime().halt(71);
                try{
                    var conexion=(java.net.HttpURLConnection)java.net.URI.create(System.getenv("PROBE_PROVEEDOR_URL")).toURL().openConnection();
                    conexion.setConnectTimeout(3000);conexion.setReadTimeout(3000);conexion.setRequestMethod("POST");conexion.setDoOutput(true);
                    try(var out=conexion.getOutputStream()){out.write(orden.getBytes(StandardCharsets.UTF_8));}
                    String captura;try(var entrada=conexion.getInputStream()){captura=new String(entrada.readAllBytes(),StandardCharsets.UTF_8);}
                    conexion.disconnect();if("PROVEEDOR".equals(fase()))Runtime.getRuntime().halt(72);
                    return new ResultadoCaptura(true,captura,new BigDecimal("31.47"),"USD","COMPLETED");
                }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
            }
        };}
        @Bean static BeanPostProcessor fronteraFinanciera(){return new BeanPostProcessor(){
            public Object postProcessAfterInitialization(Object bean,String nombre){
                if(!"FINANZAS".equals(fase()) || !nombre.equals("registroFinancieroPorOrigen"))return bean;
                return java.lang.reflect.Proxy.newProxyInstance(RegistroFinancieroPorOrigen.class.getClassLoader(),new Class<?>[]{RegistroFinancieroPorOrigen.class},(proxy,metodo,args)->{
                    try{
                        Object resultado=metodo.invoke(bean,args);
                        if(metodo.getName().equals("registrarPagoAprobado"))Runtime.getRuntime().halt(73);
                        return resultado;
                    }catch(java.lang.reflect.InvocationTargetException ex){throw ex.getTargetException();}
                });
            }
        };}
    }
}
