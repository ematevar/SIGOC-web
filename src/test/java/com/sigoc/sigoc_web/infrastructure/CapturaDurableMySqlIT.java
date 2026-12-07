package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort;
import com.sigoc.sigoc_web.modules.cobranza.api.RecuperarCapturaUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.exceptions.DiscrepanciaCapturaException;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoExternoUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TentativaCapturaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TransaccionPort;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.IngresoPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.AccesoDenegadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.PagoRechazadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort.ResultadoCaptura;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ProcesarPagoExterno;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
@SpringBootTest
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CapturaDurableMySqlIT {
    @Container static final MySQLContainer<?> MYSQL=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase2_durable");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r){
        MySqlPropiedadesPrueba.registrar(r, MYSQL);
    }
    @BeforeAll static void iniciarEvidenciaDeEjecucion() throws java.io.IOException {
        var directorio = java.nio.file.Path.of("target/fase2-crash");
        java.nio.file.Files.createDirectories(directorio);
        // Los logs individuales se conservan; el manifiesto acredita solo esta ejecucion.
        java.nio.file.Files.writeString(directorio.resolve("procesos.tsv"), "");
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsultaEnlacePagable enlaces;
    @Autowired com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TipoCambioPort cotizaciones;
    @Autowired com.sigoc.sigoc_web.modules.cobranza.application.usecases.IntentosPago intentos;
    @Autowired TentativaCapturaPort tentativas;
    @Autowired ProcesarPagoExternoUseCase externo;
    @Autowired TransaccionPort transacciones;
    @Autowired ComprobantePort comprobantes;
    @Autowired com.sigoc.sigoc_web.modules.cobranza.application.usecases.AplicarResultadoCaptura aplicador;
    @Autowired PlatformTransactionManager txManager;
    @MockitoBean PasarelaPagoExternaPort pasarela;
    @MockitoSpyBean IngresoPort ingresos;
    @BeforeEach void datos(){
        jdbc.update("DELETE FROM tentativa_captura");jdbc.update("DELETE FROM tipo_cambio");
        MySqlLineaBaseDatos.reiniciar(jdbc,clock);MySqlLineaBaseDatos.comprobante(jdbc,clock);
        when(pasarela.nombreProveedor()).thenReturn("PROVEEDOR");when(pasarela.estaHabilitada()).thenReturn(true);
        doAnswer(i->{
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());assertEquals("PENDIENTE_CAPTURA",estado());
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM tentativa_captura WHERE comprobante_abierto=800",Integer.class));return aprobada("CAP-1");
        }).when(pasarela).capturarOrden(anyString());
    }
    ResultadoCaptura aprobada(String id){return new ResultadoCaptura(true,id,new BigDecimal("31.47"),"USD","COMPLETED");}
    TentativaCaptura tentativa(){return tentativas.findByOrden("PROVEEDOR","ORD-1").orElseThrow();}
    int contar(String tabla){return jdbc.queryForObject("SELECT COUNT(*) FROM "+tabla,Integer.class);}
    String estado(){return jdbc.queryForObject("SELECT estado FROM comprobante WHERE id_comprobante=800",String.class);}
    Pago capturar(){return externo.capturarPublico("fase0-codigo","ORD-1");}
    void provocarDesconocido(){doThrow(new IllegalStateException("timeout sintetico")).when(pasarela).capturarOrden("ORD-1");assertThrows(ReglaNegocioException.class,this::capturar);}
    @Test void aprobacionYReplayConservanUnaCapturaUnPagoYUnIngreso(){
        var p=capturar();var repetido=capturar();assertEquals(p.getIdPago(),repetido.getIdPago());
        assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));assertEquals("PAGADO",estado());
        assertEquals(TentativaCaptura.Estado.CONSOLIDADA,tentativa().estado());verify(pasarela,times(1)).capturarOrden("ORD-1");
    }
    @Test void timeoutNoLiberaReservaNiCuentaRechazosNiRecaptura(){
        provocarDesconocido();assertEquals(TentativaCaptura.Estado.DESCONOCIDA,tentativa().estado());
        assertEquals("PENDIENTE_CAPTURA",estado());assertEquals(0,contar("pago"));assertEquals(0,contar("ingreso"));
        assertThrows(ReglaNegocioException.class,this::capturar);
        assertThrows(ReglaNegocioException.class,()->externo.capturarPublico("fase0-codigo","ORD-2"));
        verify(pasarela,times(1)).capturarOrden(anyString());assertEquals(1,contar("tentativa_captura"));
    }
    @ParameterizedTest @ValueSource(strings={"importe","moneda","identidad","escala"}) void respuestaIncompatibleQuedaEnRevision(String caso){
        var r=new ResultadoCaptura(true,caso.equals("identidad")?null:"CAP-1",caso.equals("importe")?BigDecimal.ONE:new BigDecimal(caso.equals("escala")?"31.471":"31.47"),caso.equals("moneda")?"EUR":"USD","COMPLETED");
        doReturn(r).when(pasarela).capturarOrden("ORD-1");assertThrows(ReglaNegocioException.class,this::capturar);
        assertEquals(TentativaCaptura.Estado.DESCONOCIDA,tentativa().estado());assertEquals("PENDIENTE_CAPTURA",estado());
        assertEquals(0,contar("pago"));assertEquals(0,contar("ingreso"));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='CAPTURA_ESCALADA_GERENTE'",Integer.class));
    }
    @Test void rechazoFirmeConfirmaIntentoYPermiteOtraOrdenSinReutilizarLaAnterior(){
        doReturn(new ResultadoCaptura(false,"CAP-REJ",new BigDecimal("31.47"),"USD","DECLINED")).when(pasarela).capturarOrden("ORD-1");
        assertThrows(PagoRechazadoException.class,this::capturar);assertEquals(TentativaCaptura.Estado.RECHAZADA,tentativa().estado());
        assertEquals("EMITIDO",estado());assertEquals(1,contar("pago"));assertEquals(0,contar("ingreso"));
        assertThrows(PagoRechazadoException.class,this::capturar);verify(pasarela,times(1)).capturarOrden("ORD-1");
        externo.capturarPublico("fase0-codigo","ORD-2");assertEquals(2,contar("pago"));assertEquals(1,contar("ingreso"));assertEquals(2,contar("tentativa_captura"));
    }
    @Test void falloLocalConservaResultadoConfirmadoYSnapshotParaReintentarSinHttp(){
        doAnswer(i->{i.callRealMethod();throw new IllegalStateException("tras ingreso durable");}).when(ingresos).guardar(any());
        assertThrows(RuntimeException.class,this::capturar);assertEquals(TentativaCaptura.Estado.CONFIRMADA,tentativa().estado());
        assertEquals(0,contar("pago"));assertEquals(0,contar("ingreso"));assertEquals("PENDIENTE_CAPTURA",estado());
        doCallRealMethod().when(ingresos).guardar(any());
        jdbc.update("INSERT INTO tipo_cambio(moneda_origen,moneda_destino,valor,fecha_actualizacion) VALUES('USD','PEN',4.0000,CURRENT_TIMESTAMP)");
        var p=capturar();assertEquals(new BigDecimal("3.7500"),p.getTipoCambio());assertEquals(new BigDecimal("31.47"),p.getMontoCobro());
        assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));verify(pasarela,times(1)).capturarOrden("ORD-1");
    }
    @Autowired org.springframework.context.ApplicationContext contexto;
    @Test void soloExisteUnProcesadorDeCapturaYElReplayNoRecaptura(){
        assertEquals(1,contexto.getBeansOfType(ProcesarPagoExternoUseCase.class).size());
        assertInstanceOf(ProcesarPagoExterno.class,externo);
        provocarDesconocido();assertThrows(ReglaNegocioException.class,this::capturar);
        verify(pasarela,times(1)).capturarOrden("ORD-1");
    }
    @Test void suspensionImpideNuevasOperacionesPeroPermiteRecuperarUnaPendiente(){
        provocarDesconocido();
        var c=new ProcesarPagoExterno(enlaces,comprobantes,cotizaciones,pasarela,tentativas,transacciones,aplicador,intentos,clock,false);
        assertThrows(ReglaNegocioException.class,()->c.capturarPublico("fase0-codigo","ORD-NUEVA"));
        assertThrows(ReglaNegocioException.class,()->c.crearOrdenPublica("fase0-codigo","r","c"));
        var t=tentativa();assertEquals("CONSOLIDADA",recuperacion.resolver(CONT,t.id(),t.version(),evidenciaAprobada()).estado());
        verify(pasarela,times(1)).capturarOrden(anyString());
    }
    @Test void httpSuspendeTxExteriorYLiberaLocksAntesDeConsolidar() throws Exception {
        var pool=Executors.newSingleThreadExecutor();
        doAnswer(i->{
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            pool.submit(()->transacciones.ejecutarNueva(()->comprobantes.findByIdParaActualizar(800).orElseThrow())).get(5,TimeUnit.SECONDS);
            return aprobada("CAP-1");
        }).when(pasarela).capturarOrden("ORD-1");
        try{
            new TransactionTemplate(txManager).executeWithoutResult(status->{capturar();assertTrue(TransactionSynchronizationManager.isActualTransactionActive());status.setRollbackOnly();});
            assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
    @Autowired RecuperarCapturaUseCase recuperacion;
    static final UsuarioSesion CONT=new UsuarioSesion(4,"cont","Contador",RolSistema.CONTADOR,false);
    RecuperarCapturaUseCase.Evidencia evidencia(RecuperarCapturaUseCase.ResultadoProveedor resultado,String captura){
        String doc="PROVEEDOR|ORD-1|"+captura+"|31.47|USD|"+resultado;
        byte[] bytes=doc.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        try{return new RecuperarCapturaUseCase.Evidencia("PROVEEDOR","ORD-1",captura,new BigDecimal("31.47"),"USD",resultado,"recibo-sintetico-001",
                java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)),bytes);
        }catch(Exception ex){throw new AssertionError(ex);}
    }
    RecuperarCapturaUseCase.Evidencia evidenciaAprobada(){return evidencia(RecuperarCapturaUseCase.ResultadoProveedor.APROBADO,"CAP-1");}
    @Test void resolucionSupervisadaVerificaEvidenciaVinculosYReplay(){
        provocarDesconocido();var t=tentativa();var e=evidenciaAprobada();
        var r=recuperacion.resolver(CONT,t.id(),t.version(),e);var repetida=recuperacion.resolver(CONT,t.id(),t.version(),e);
        assertEquals("CONSOLIDADA",r.estado());assertEquals(r.idPago(),repetida.idPago());
        assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));assertEquals("PAGADO",estado());
        assertEquals(4,tentativa().idOperador());assertEquals(e.huellaSha256(),tentativa().huellaSha256());
        var detalle=jdbc.queryForObject("SELECT detalle FROM auditoria_evento WHERE accion='CAPTURA_RESOLUCION_SUPERVISADA' ORDER BY id_evento DESC LIMIT 1",String.class);
        assertTrue(detalle.contains(e.referencia()));assertTrue(detalle.contains(e.huellaSha256()));
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='CAPTURA_RESOLUCION_SUPERVISADA' AND id_usuario=4 AND rol='CONTADOR'",Integer.class));
        verify(pasarela,times(1)).capturarOrden(anyString());
    }
    @Test void discrepanciaDeEvidenciaSeEscalaSinCambiarReserva(){
        provocarDesconocido();var t=tentativa();var base=evidenciaAprobada();
        var e=new RecuperarCapturaUseCase.Evidencia("OTRO",base.orden(),base.captura(),base.monto(),base.moneda(),base.resultado(),base.referencia(),base.huellaSha256(),base.documentoProveedor());
        assertThrows(DiscrepanciaCapturaException.class,()->recuperacion.resolver(CONT,t.id(),t.version(),e));
        assertEquals(t.version(),tentativa().version());assertEquals("PENDIENTE_CAPTURA",estado());assertEquals(0,contar("pago"));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='CAPTURA_ESCALADA_GERENTE' AND id_usuario=4",Integer.class));
    }
    @Test void permisoNoSustituyeDocumentoYHuella(){
        provocarDesconocido();var t=tentativa();var base=evidenciaAprobada();
        var e=new RecuperarCapturaUseCase.Evidencia(base.proveedor(),base.orden(),base.captura(),base.monto(),base.moneda(),base.resultado(),base.referencia(),base.huellaSha256(),"alterado".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThrows(ReglaNegocioException.class,()->recuperacion.resolver(CONT,t.id(),t.version(),e));
        assertEquals(0,contar("pago"));assertEquals(t.version(),tentativa().version());
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='CAPTURA_ESCALADA_GERENTE' AND id_usuario=4",Integer.class));
    }
    @Test void gerenteNoSustituyeAlContadorNiAutorizaUnaResolucionDiscrepante(){
        provocarDesconocido();var t=tentativa();var gerente=new UsuarioSesion(9,"ger","Gerente",RolSistema.GERENTE,false);
        assertThrows(AccesoDenegadoException.class,()->recuperacion.resolver(gerente,t.id(),t.version(),evidenciaAprobada()));
        assertThrows(AccesoDenegadoException.class,()->recuperacion.pendientes(gerente));assertEquals(0,contar("pago"));
    }
    @Test void integridadUnoAUnoAlteradaSeEscalaSinCrearOtroIngreso(){
        var pago=capturar();var t=tentativa();jdbc.update("UPDATE ingreso SET id_pago=NULL WHERE id_pago=?",pago.getIdPago());
        assertThrows(DiscrepanciaCapturaException.class,()->recuperacion.resolver(CONT,t.id(),t.version(),evidenciaAprobada()));
        assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));assertEquals("PAGADO",estado());
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='CAPTURA_ESCALADA_GERENTE' AND id_usuario=4",Integer.class));
        verify(pasarela,times(1)).capturarOrden(anyString());
    }
    @Test void dosResolutoresAplicanUnaSolaConsolidacion() throws Exception {
        provocarDesconocido();var t=tentativa();var e=evidenciaAprobada();var inicio=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        Callable<RecuperarCapturaUseCase.Resolucion> resolver=()->{assertTrue(inicio.await(5,TimeUnit.SECONDS));return recuperacion.resolver(CONT,t.id(),t.version(),e);};
        try{var uno=pool.submit(resolver);var dos=pool.submit(resolver);inicio.countDown();var a=uno.get(20,TimeUnit.SECONDS);var b=dos.get(20,TimeUnit.SECONDS);assertEquals(a.idPago(),b.idPago());assertEquals("CONSOLIDADA",a.estado());}
        finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
        assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));verify(pasarela,times(1)).capturarOrden(anyString());
    }
    @ParameterizedTest @ValueSource(strings={"aprobada","desconocida","contradictoria"})
    void respuestaTardiaNoDeshaceLaResolucionSupervisada(String caso) throws Exception {
        var entro=new CountDownLatch(1);var responder=new CountDownLatch(1);var pool=Executors.newSingleThreadExecutor();
        doAnswer(i->{assertFalse(TransactionSynchronizationManager.isActualTransactionActive());entro.countDown();assertTrue(responder.await(20,TimeUnit.SECONDS));
            return caso.equals("desconocida")?ResultadoCaptura.desconocido("tardia"):aprobada(caso.equals("contradictoria")?"OTRA-CAP":"CAP-1");
        }).when(pasarela).capturarOrden("ORD-1");
        try{
            var futura=pool.submit(this::capturar);assertTrue(entro.await(5,TimeUnit.SECONDS));var t=tentativa();
            var r=recuperacion.resolver(CONT,t.id(),t.version(),evidenciaAprobada());responder.countDown();
            if(caso.equals("contradictoria"))assertThrows(ExecutionException.class,()->futura.get(10,TimeUnit.SECONDS));
            else assertEquals(r.idPago(),futura.get(10,TimeUnit.SECONDS).getIdPago());
            assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));assertEquals("PAGADO",estado());
        }finally{responder.countDown();pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
    @Test void rechazoSupervisadoConservaPagoRechazadoSinIngreso(){
        provocarDesconocido();var t=tentativa();var r=recuperacion.resolver(CONT,t.id(),t.version(),evidencia(RecuperarCapturaUseCase.ResultadoProveedor.RECHAZADO,null));
        assertEquals("RECHAZADA",r.estado());assertEquals("EMITIDO",estado());assertEquals(1,contar("pago"));assertEquals(0,contar("ingreso"));verify(pasarela,times(1)).capturarOrden(anyString());
    }
    @Test void desconocidoSupervisadoPermaneceEnRevision(){
        provocarDesconocido();var t=tentativa();var r=recuperacion.resolver(CONT,t.id(),t.version(),evidencia(RecuperarCapturaUseCase.ResultadoProveedor.DESCONOCIDO,null));
        assertEquals("DESCONOCIDA",r.estado());assertNull(r.idPago());assertEquals("PENDIENTE_CAPTURA",estado());assertEquals(0,contar("pago"));assertEquals(0,contar("ingreso"));
        assertThrows(ReglaNegocioException.class,this::capturar);verify(pasarela,times(1)).capturarOrden(anyString());
    }
    @Test void reservaInconsistenteSinTentativaNuncaSeInventa(){
        jdbc.update("UPDATE comprobante SET estado='PENDIENTE_CAPTURA' WHERE id_comprobante=800");
        var lista=recuperacion.pendientes(CONT);assertEquals(1,lista.size());assertEquals("INCONSISTENCIA_SIN_TENTATIVA",lista.getFirst().estado());assertNull(lista.getFirst().idTentativa());
        assertThrows(ReglaNegocioException.class,()->recuperacion.resolver(CONT,null,0,evidenciaAprobada()));assertEquals(0,contar("tentativa_captura"));assertEquals("PENDIENTE_CAPTURA",estado());
    }
    @Test void versionObsoletaNoResuelveUnaIncertidumbrePosterior(){
        provocarDesconocido();var t=tentativa();recuperacion.resolver(CONT,t.id(),t.version(),evidencia(RecuperarCapturaUseCase.ResultadoProveedor.DESCONOCIDO,null));
        assertThrows(ReglaNegocioException.class,()->recuperacion.resolver(CONT,t.id(),t.version(),evidenciaAprobada()));assertEquals(0,contar("pago"));assertEquals("PENDIENTE_CAPTURA",estado());
    }
    record Proceso(Process proceso,java.nio.file.Path log) {}
    Proceso iniciarProceso(String fase,String proveedor,java.nio.file.Path evidencia,String huella,String resultado) throws Exception {
        var directorio=java.nio.file.Path.of("target/fase2-crash").toAbsolutePath();java.nio.file.Files.createDirectories(directorio);
        var log=directorio.resolve(fase+"-"+UUID.randomUUID()+".log");
        String ejecutable=System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("windows")?"java.exe":"java";
        var ejecutableJava=java.nio.file.Path.of(System.getProperty("java.home"),"bin",ejecutable).toString();
        String cp=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
        var builder=new ProcessBuilder(ejecutableJava,"-cp",cp,CapturaProcesoProbe.class.getName());
        var env=builder.environment();env.put("PROBE_FASE",fase);env.put("PROBE_JDBC_URL",MYSQL.getJdbcUrl());env.put("PROBE_JDBC_USER",MYSQL.getUsername());
        env.put("SPRING_DATASOURCE_PASSWORD",MYSQL.getPassword());env.put("PROBE_PROVEEDOR_URL",proveedor);
        env.put("PROBE_EVIDENCIA",evidencia.toAbsolutePath().toString());env.put("PROBE_HUELLA",huella);env.put("PROBE_RESULTADO",resultado);
        builder.redirectErrorStream(true).redirectOutput(log.toFile());return new Proceso(builder.start(),log);
    }
    void esperarProceso(Proceso p,int codigo) throws Exception {
        try{
            if(!p.proceso().waitFor(45,TimeUnit.SECONDS))fail("El proceso no termino en 45 s: "+p.log());
            assertEquals(codigo,p.proceso().exitValue(),()->{
                try{return java.nio.file.Files.readString(p.log());}catch(Exception ex){return p.log().toString();}
            });
            java.nio.file.Files.writeString(java.nio.file.Path.of("target/fase2-crash/procesos.tsv"),p.proceso().pid()+"\t"+codigo+"\t"+p.log()+"\n",
                    java.nio.file.StandardOpenOption.CREATE,java.nio.file.StandardOpenOption.APPEND);
        }finally{if(p.proceso().isAlive()){p.proceso().destroyForcibly();assertTrue(p.proceso().waitFor(5,TimeUnit.SECONDS));}}
    }
    @ParameterizedTest @ValueSource(strings={"RESERVA","PROVEEDOR","FINANZAS","COMMIT"})
    void caidaRealYReinicioEnNuevaJvmPreservanLaCapturaDurable(String frontera) throws Exception {
        var proveedor=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        var executor=Executors.newCachedThreadPool();proveedor.setExecutor(executor);
        var cargos=new java.util.concurrent.atomic.AtomicInteger();var recibo=new java.util.concurrent.atomic.AtomicReference<byte[]>();
        proveedor.createContext("/captura",intercambio->{
            try{
                String orden=new String(intercambio.getRequestBody().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
                if(!orden.equals("ORD-1"))throw new AssertionError(orden);
                cargos.incrementAndGet();recibo.set("PROVEEDOR|ORD-1|CAP-PROCESO|31.47|USD|COMPLETED".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                byte[] b="CAP-PROCESO".getBytes(java.nio.charset.StandardCharsets.UTF_8);intercambio.sendResponseHeaders(201,b.length);intercambio.getResponseBody().write(b);
            }finally{intercambio.close();}
        });proveedor.start();
        var documento=java.nio.file.Path.of("target/fase2-crash/evidencia-"+frontera+".txt");
        String url="http://127.0.0.1:"+proveedor.getAddress().getPort()+"/captura";
        try{
            var caida=iniciarProceso(frontera,url,documento,"pendiente","pendiente");
            int codigo=switch(frontera){case "RESERVA"->71;case "PROVEEDOR"->72;case "FINANZAS"->73;default->74;};
            esperarProceso(caida,codigo);assertTrue(MYSQL.isRunning());
            var t=tentativa();var esperado=switch(frontera){case "FINANZAS"->TentativaCaptura.Estado.CONFIRMADA;case "COMMIT"->TentativaCaptura.Estado.CONSOLIDADA;default->TentativaCaptura.Estado.RESERVADA;};
            assertEquals(esperado,t.estado());assertEquals(frontera.equals("COMMIT")?1:0,contar("pago"));assertEquals(frontera.equals("COMMIT")?1:0,contar("ingreso"));
            assertEquals(frontera.equals("RESERVA")?0:1,cargos.get());
            byte[] bytes=frontera.equals("RESERVA")?"Consulta proveedor sin confirmacion; no recapturar".getBytes(java.nio.charset.StandardCharsets.UTF_8):recibo.get();
            assertNotNull(bytes);java.nio.file.Files.write(documento,bytes);
            String hash=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
            jdbc.update("INSERT INTO tipo_cambio(moneda_origen,moneda_destino,valor,fecha_actualizacion) VALUES('USD','PEN',4.2000,CURRENT_TIMESTAMP)");
            String resultado=frontera.equals("RESERVA")?"DESCONOCIDO":"APROBADO";
            var reinicio=iniciarProceso("RECUPERAR",url,documento,hash,resultado);
            Proceso segundo=frontera.equals("FINANZAS")?iniciarProceso("RECUPERAR",url,documento,hash,resultado):null;
            try{esperarProceso(reinicio,0);if(segundo!=null)esperarProceso(segundo,0);}
            finally{if(segundo!=null && segundo.proceso().isAlive()){segundo.proceso().destroyForcibly();segundo.proceso().waitFor(5,TimeUnit.SECONDS);}}
            assertNotEquals(caida.proceso().pid(),reinicio.proceso().pid());
            if(frontera.equals("RESERVA")){
                assertEquals(TentativaCaptura.Estado.DESCONOCIDA,tentativa().estado());assertEquals("PENDIENTE_CAPTURA",estado());assertEquals(0,contar("pago"));assertEquals(0,contar("ingreso"));
                assertThrows(ReglaNegocioException.class,this::capturar);
            }else{
                assertEquals(TentativaCaptura.Estado.CONSOLIDADA,tentativa().estado());assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));assertEquals("PAGADO",estado());
                assertEquals(0,new BigDecimal("3.7500").compareTo(jdbc.queryForObject("SELECT tipo_cambio FROM pago",BigDecimal.class)));
                assertEquals(0,new BigDecimal("31.47").compareTo(jdbc.queryForObject("SELECT monto_cobro FROM pago",BigDecimal.class)));
                assertEquals(tentativa().idPago(),capturar().getIdPago());
            }
            verify(pasarela,never()).capturarOrden(anyString());assertEquals(frontera.equals("RESERVA")?0:1,cargos.get());
            assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='CAPTURA_RESOLUCION_SUPERVISADA' AND id_usuario=4",Integer.class)>0);
        }finally{proveedor.stop(0);executor.shutdownNow();assertTrue(executor.awaitTermination(5,TimeUnit.SECONDS));}
    }
    @Autowired org.springframework.web.context.WebApplicationContext webContexto;
    @Test void resolucionAutenticadaHttpConsolidaUnaVezYAuditaOperador() throws Exception {
        provocarDesconocido();var t=tentativa();var e=evidenciaAprobada();
        var mvc=org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(webContexto).build();
        var session=new org.springframework.mock.web.MockHttpSession();
        var actor=new UsuarioSesion(4,"fixture-usuario-4","Contador",RolSistema.CONTADOR,false);
        session.setAttribute(com.sigoc.sigoc_web.support.autorizacion.api.SesionHttp.ATTR_USUARIO,actor);
        session.setAttribute(com.sigoc.sigoc_web.support.autorizacion.api.SesionHttp.ATTR_CSRF,"csrf-recuperacion");
        String json="{\"versionEsperada\":"+t.version()+",\"proveedor\":\"PROVEEDOR\",\"orden\":\"ORD-1\",\"captura\":\"CAP-1\",\"monto\":31.47,\"moneda\":\"USD\",\"resultado\":\"APROBADO\",\"referencia\":\"expediente-http-001\",\"huellaSha256\":\""+e.huellaSha256()+"\"}";
        var metadata=new org.springframework.mock.web.MockMultipartFile("resolucion","","application/json",json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var file=new org.springframework.mock.web.MockMultipartFile("documento","proveedor.txt","text/plain",e.documentoProveedor());
        for(int i=0;i<2;i++)mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/pagos/capturas/"+t.id()+"/resolver")
                .file(metadata).file(file).session(session).header("X-CSRF-TOKEN","csrf-recuperacion"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.estado").value("CONSOLIDADA"));
        assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='CAPTURA_RESOLUCION_SUPERVISADA' AND id_usuario=4",Integer.class)>0);
        verify(pasarela,times(1)).capturarOrden(anyString());
    }

    @Test void suspensionPermiteConsolidarResultadoConfirmadoSinOtraCaptura(){
        doAnswer(i->{i.callRealMethod();throw new IllegalStateException("fallo de consolidacion sintetico");}).when(ingresos).guardar(any());
        assertThrows(org.springframework.dao.InvalidDataAccessApiUsageException.class,this::capturar);
        assertEquals(TentativaCaptura.Estado.CONFIRMADA,tentativa().estado());
        doCallRealMethod().when(ingresos).guardar(any());
        var suspendido=new ProcesarPagoExterno(enlaces,comprobantes,cotizaciones,pasarela,tentativas,transacciones,aplicador,intentos,clock,false);
        var pago=suspendido.capturarPublico("fase0-codigo","ORD-1");
        assertEquals(pago.getIdPago(),suspendido.capturarPublico("fase0-codigo","ORD-1").getIdPago());
        assertEquals(1,contar("pago"));assertEquals(1,contar("ingreso"));verify(pasarela,times(1)).capturarOrden(anyString());
    }

}
