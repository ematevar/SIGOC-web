package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.PasswordHasherPort;
import com.sigoc.sigoc_web.modules.identidad.domain.services.CaptchaService;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoExternoUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.fixtures.RostroSintetico;
import com.sigoc.sigoc_web.modules.personal.domain.models.DeteccionRostro;
import com.sigoc.sigoc_web.modules.personal.domain.models.EmbeddingFacial;
import com.sigoc.sigoc_web.modules.personal.domain.models.PasoVida;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.MotorReconocimientoFacialPort;
import com.sigoc.sigoc_web.modules.personal.infrastructure.adapters.MotorFacialSimuladoAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.*;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.nio.file.*;
import java.time.Clock;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
/** Aplicacion y MySQL reales; solo CAPTCHA determinista y proveedor externo simulado. */
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.DEFINED_PORT,properties={
 "server.address=127.0.0.1","sigoc.biometria.motor=simulado"})
@Testcontainers
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class NavegadorFase3MySqlIT {
 private static final int PUERTO_PRUEBA=puertoLibre();
 private static int puertoLibre(){
  try(var socket=new java.net.ServerSocket(0,0,java.net.InetAddress.getByName("127.0.0.1"))){return socket.getLocalPort();}
  catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}
 }
 @Container static final MySQLContainer<?> MYSQL=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase3_browser");
 @DynamicPropertySource static void base(DynamicPropertyRegistry r){
        MySqlPropiedadesPrueba.registrar(r, MYSQL);
        r.add("server.port",()->PUERTO_PRUEBA);
        r.add("sigoc.web.base-url",()->"http://127.0.0.1:"+PUERTO_PRUEBA);
    }
 @LocalServerPort int puerto;
 @Autowired JdbcTemplate jdbc;@Autowired Clock clock;@Autowired PasswordHasherPort hasher;
 @Autowired ProcesarPagoExternoUseCase externo;
 @MockitoSpyBean CaptchaService captcha;
 @MockitoBean PasarelaPagoExternaPort proveedor;
 @MockitoSpyBean MotorReconocimientoFacialPort motorFacial;
 // Mismas identidades sinteticas que scripts/fase4-flujos.cjs.
 private static final int IDENTIDAD_ENROLADA=0x1234,IDENTIDAD_DUDOSA=0x0D0D;
 @Test void navegadorRealConCincoPerfilesYEsquemaDurable() throws Exception {
  doReturn("F3TEST").when(captcha).generar();
  simularCoincidenciaDudosa();
  jdbc.update("DELETE FROM tentativa_captura");MySqlLineaBaseDatos.reiniciar(jdbc,clock);MySqlLineaBaseDatos.comprobante(jdbc,clock);
  jdbc.update("DELETE FROM usuario");jdbc.update("DELETE FROM rol");jdbc.update("DELETE FROM tipo_cambio");
  String hash=hasher.hash("PruebaFase3abc9");String[] roles={"ADMIN","GERENTE","RESIDENTE","ALMACENERO","CONTADOR"};
  for(int i=0;i<roles.length;i++){
   jdbc.update("INSERT INTO rol(id_rol,nombre_rol,activo) VALUES(?,?,1)",i+1,roles[i]);
   jdbc.update("INSERT INTO usuario(id_usuario,nombre_completo,usuario_login,contrasena_hash,id_rol,estado,activo) VALUES(?,?,?,?,?,1,1)",i+1,roles[i],roles[i].toLowerCase(),hash,i+1);
  }
  byte[] sal=Base64.getDecoder().decode("U0lHT0MtREVNT1NUUkFDSU9OLVNBTFQ=");
  String inicial="PBKDF2$600000$"+Base64.getEncoder().encodeToString(sal)+"$"+Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec("PruebaFase3abc9".toCharArray(),sal,600000,256)).getEncoded());
  jdbc.update("INSERT INTO usuario(id_usuario,nombre_completo,usuario_login,contrasena_hash,id_rol,estado,activo) VALUES(6,'Inicial F3','inicial',?,5,1,1)",inicial);
  jdbc.update("INSERT INTO tipo_cambio(moneda_origen,moneda_destino,valor,fecha_actualizacion) VALUES('USD','PEN',3.7500,CURRENT_TIMESTAMP)");
  copiarComprobante(701,801,"fase3-proveedor");copiarComprobante(702,802,"fase3-incierta");copiarComprobante(703,803,"fase3-unknown-nueva");
  when(proveedor.estaHabilitada()).thenReturn(true);when(proveedor.nombreProveedor()).thenReturn("PROVEEDOR");
  when(proveedor.crearOrden(any(),anyString(),anyString(),anyString(),anyString(),anyString())).thenAnswer(i->new PasarelaPagoExternaPort.OrdenExterna("ORD-F3","CREATED",i.<String>getArgument(4)+"&token=ORD-F3"));
  when(proveedor.capturarOrden("ORD-F3")).thenReturn(new PasarelaPagoExternaPort.ResultadoCaptura(true,"CAP-F3",new BigDecimal("31.47"),"USD","COMPLETED"));
  when(proveedor.capturarOrden("ORD-INCIERTA")).thenReturn(PasarelaPagoExternaPort.ResultadoCaptura.desconocido("Interrupcion sintetica F3"));
  when(proveedor.capturarOrden("ORD-UNKNOWN-F3")).thenReturn(PasarelaPagoExternaPort.ResultadoCaptura.desconocido("Interrupcion sintetica durante callback F3"));
  assertThrows(ReglaNegocioException.class,()->externo.capturarPublico("fase3-incierta","ORD-INCIERTA"));
  Path log=Path.of("target/fase3-browser.log");
  var builder=new ProcessBuilder("node","scripts/fase3-browser.cjs").redirectErrorStream(true).redirectOutput(log.toFile());
  builder.environment().put("SIGOC_BROWSER_BASE_URL","http://127.0.0.1:"+puerto);
  Process proceso=builder.start();
  try {
   boolean terminado=proceso.waitFor(480,TimeUnit.SECONDS);
   if(!terminado){
    String detalle=Files.exists(log)?Files.readString(log):"Sin log del proceso";
    fail("Timeout del navegador: "+log+"\n"+detalle.substring(Math.max(0,detalle.length()-15000)));
   }
   assertEquals(0,proceso.exitValue(),()->{try{return Files.readString(log);}catch(Exception e){return e.toString();}});
   String informe=Files.readString(Path.of("target/fase3-browser.json"));assertTrue(informe.contains("\"passed\": true"));assertTrue(informe.contains("\"browser_closed\": true"));
   assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM pago p LEFT JOIN ingreso i ON i.id_pago=p.id_pago WHERE p.estado='APROBADO' AND (i.id_ingreso IS NULL OR p.monto<>i.monto OR p.id_obra<>i.id_obra)",Integer.class));
   assertEquals("DESCONOCIDA",jdbc.queryForObject("SELECT estado FROM tentativa_captura WHERE id_orden_externa='ORD-INCIERTA'",String.class));
   verify(proveedor,times(1)).capturarOrden("ORD-INCIERTA");verify(proveedor,times(1)).capturarOrden("ORD-F3");verify(proveedor,times(1)).capturarOrden("ORD-UNKNOWN-F3");
   assertEquals("DESCONOCIDA",jdbc.queryForObject("SELECT estado FROM tentativa_captura WHERE id_orden_externa='ORD-UNKNOWN-F3'",String.class));
   assertEquals(3,jdbc.queryForObject("SELECT COUNT(*) FROM pago WHERE estado='APROBADO'",Integer.class));
   assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM pago WHERE id_comprobante IN (802,803)",Integer.class));
   assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM plantilla_facial WHERE activo=1 AND embedding_cifrado IS NOT NULL",Integer.class));
   assertEquals(3,jdbc.queryForObject("SELECT COUNT(*) FROM asistencia WHERE metodo_entrada='FACIAL'",Integer.class));
   assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM asistencia WHERE metodo_salida='FACIAL'",Integer.class));
  } finally {
   if(proceso.isAlive()){
    var hijos=proceso.descendants().toList();hijos.forEach(ProcessHandle::destroy);proceso.destroy();
    if(!proceso.waitFor(3,TimeUnit.SECONDS)){hijos.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);proceso.destroyForcibly();}
   }
  }
 }
 /**
  * El motor simulado genera vectores casi ortogonales entre identidades. Para ejercitar la confirmacion 1:1
  * real, la identidad DUDOSA se traduce a un vector con similitud 0.40 frente a la enrolada (entre 0.363 y 0.45).
  */
 private void simularCoincidenciaDudosa(){
  float[] enrolada=vectorSimulado(IDENTIDAD_ENROLADA);float[] otra=vectorSimulado(IDENTIDAD_DUDOSA);
  EmbeddingFacial marcador=new EmbeddingFacial(otra);
  double proyeccion=new EmbeddingFacial(enrolada).similitudCoseno(marcador);
  double norma=Math.sqrt(1-proyeccion*proyeccion);
  float[] mezcla=new float[EmbeddingFacial.DIMENSION];
  for(int i=0;i<mezcla.length;i++)mezcla[i]=(float)(0.40*enrolada[i]+Math.sqrt(1-0.40*0.40)*(otra[i]-proyeccion*enrolada[i])/norma);
  EmbeddingFacial dudoso=new EmbeddingFacial(mezcla);
  doAnswer(i->{
   @SuppressWarnings("unchecked") var deteccion=(Optional<DeteccionRostro>)i.callRealMethod();
   return deteccion.map(d->d.embedding().similitudCoseno(marcador)<0.99?d
     :new DeteccionRostro(d.ojoDerecho(),d.ojoIzquierdo(),d.nariz(),d.bocaDerecha(),d.bocaIzquierda(),d.puntaje(),dudoso));
  }).when(motorFacial).analizar(any(byte[].class));
 }
 private static float[] vectorSimulado(int identidad){
  return new MotorFacialSimuladoAdapter().analizar(RostroSintetico.jpeg(identidad,PasoVida.FRENTE,0)).orElseThrow().embedding().valores();
 }
 private void copiarComprobante(int val,int comp,String codigo){
  jdbc.update("INSERT INTO valorizacion(id_valorizacion,id_obra,numero,periodo,periodo_inicio,periodo_fin,fecha_emision,avance_acumulado,porcentaje_avance_periodo,subtotal,igv,total,monto_valorizado,estado,activo) SELECT ?,id_obra,?,periodo,periodo_inicio,periodo_fin,fecha_emision,avance_acumulado,porcentaje_avance_periodo,subtotal,igv,total,monto_valorizado,estado,activo FROM valorizacion WHERE id_valorizacion=700",val,val);
  jdbc.update("INSERT INTO comprobante(id_comprobante,id_valorizacion,tipo_comprobante,serie,numero,serie_numero,fecha_emision,subtotal,igv,total,codigo_pago,vence_el,estado,activo) SELECT ?,?,tipo_comprobante,serie,?,?,fecha_emision,subtotal,igv,total,?,vence_el,estado,activo FROM comprobante WHERE id_comprobante=800",comp,val,comp,"CV01-"+comp,codigo);
 }
}
