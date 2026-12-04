package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TransaccionPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ValorizacionPort;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarAsistenciaUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarPlanillaUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.AsistenciaPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CompraPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.StockMaterialPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.BloqueoObraPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.PagoRechazadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.contracts.CompraPortContrato;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import java.time.Clock;
import com.sigoc.sigoc_web.modules.finanzas.api.RegistroFinancieroPorOrigen;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ContratosFase1MySqlIT implements CompraPortContrato {
    @Container static final MySQLContainer<?> MYSQL=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase1_contratos");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r){
        MySqlPropiedadesPrueba.registrar(r, MYSQL);
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired CompraPort compraPort;
    @Autowired StockMaterialPort materiales;
    @Autowired BloqueoObraPort obras;
    @Autowired ComprobantePort comprobantes;
    @Autowired ValorizacionPort valorizaciones;
    @Autowired PlatformTransactionManager txManager;
    @BeforeEach void datos(){
        MySqlLineaBaseDatos.reiniciar(jdbc,clock);
        MySqlLineaBaseDatos.comprobante(jdbc,clock);
        jdbc.update("INSERT INTO material(id_material,nombre,unidad_medida,stock_actual,stock_minimo,costo_unitario_ref,activo) VALUES(301,'Segundo','u',100,10,5,1)");
    }
    public CompraPort compras(){return compraPort;}
    public int numeroDetalles(){return jdbc.queryForObject("SELECT COUNT(*) FROM detalle_compra",Integer.class);}
    @ParameterizedTest
    @CsvSource({"material,id_material,300","obra,id_obra,100","comprobante,id_comprobante,800","valorizacion,id_valorizacion,700"})
    void lecturaParaActualizarRetieneLockHastaCommit(String tabla,String pk,int id) throws Exception {
        var pool=Executors.newSingleThreadExecutor();
        var tx=new TransactionTemplate(txManager);
        var iniciada=new CountDownLatch(1);
        try {
            Future<?>[] escritura=new Future<?>[1];
            tx.executeWithoutResult(status->{
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                var encontrada=switch(tabla){
                    case "material" -> materiales.findByIdParaActualizar(id);
                    case "obra" -> obras.findByIdParaActualizar(id);
                    case "comprobante" -> comprobantes.findByIdParaActualizar(id);
                    default -> valorizaciones.findByIdParaActualizar(id);
                };
                assertTrue(encontrada.isPresent());
                escritura[0]=pool.submit(()->tx.executeWithoutResult(otra->{
                    // Conexion adquirida antes de anunciar el intento de escritura concurrente.
                    jdbc.queryForObject("SELECT CONNECTION_ID()",Long.class);
                    iniciada.countDown();
                    jdbc.update("UPDATE "+tabla+" SET activo=activo WHERE "+pk+"=?",id);
                }));
                try { assertTrue(iniciada.await(5,TimeUnit.SECONDS)); }
                catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
                assertThrows(TimeoutException.class,()->escritura[0].get(250,TimeUnit.MILLISECONDS));
            });
            escritura[0].get(5,TimeUnit.SECONDS);
        } finally {pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
    @Autowired TransaccionPort transacciones;
    @org.junit.jupiter.api.Test void nuevaSuspendeLaExteriorYConfirmaIndependientemente(){
        var exterior=new TransactionTemplate(txManager);
        exterior.executeWithoutResult(status->{
            long conexion=jdbc.queryForObject("SELECT CONNECTION_ID()",Long.class);
            transacciones.ejecutarNueva(()->{
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                assertNotEquals(conexion,jdbc.queryForObject("SELECT CONNECTION_ID()",Long.class));
                jdbc.update("UPDATE material SET stock_actual=101 WHERE id_material=300");
                return null;
            });
            assertEquals(conexion,jdbc.queryForObject("SELECT CONNECTION_ID()",Long.class));
            status.setRollbackOnly();
        });
        assertEquals(101,jdbc.queryForObject("SELECT stock_actual FROM material WHERE id_material=300",Integer.class));
    }
    @org.junit.jupiter.api.Test void rechazoConfirmaPeroFalloTecnicoRevierteEnTxNueva(){
        var rechazo=new com.sigoc.sigoc_web.shared.kernel.exceptions.PagoRechazadoException("rechazo contrato");
        assertSame(rechazo,assertThrows(rechazo.getClass(),()->transacciones.ejecutarNuevaSinRollbackPagoRechazado(()->{
            jdbc.update("UPDATE material SET stock_actual=102 WHERE id_material=300");throw rechazo;
        })));
        var tecnico=new IllegalStateException("fallo contrato");
        assertSame(tecnico,assertThrows(tecnico.getClass(),()->transacciones.ejecutarNuevaSinRollbackPagoRechazado(()->{
            jdbc.update("UPDATE material SET stock_actual=103 WHERE id_material=300");throw tecnico;
        })));
        assertEquals(102,jdbc.queryForObject("SELECT stock_actual FROM material WHERE id_material=300",Integer.class));
        assertThrows(rechazo.getClass(),()->transacciones.ejecutarNueva(()->{
            jdbc.update("UPDATE material SET stock_actual=104 WHERE id_material=300");throw rechazo;
        }));
        assertEquals(102,jdbc.queryForObject("SELECT stock_actual FROM material WHERE id_material=300",Integer.class));
    }
    @Autowired PagoPort pagos;
    private com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago rechazo(String codigo,java.time.LocalDateTime fecha,boolean activo){
        var p=new com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago();
        p.setIdObra(100);p.setIdValorizacion(700);p.setIdComprobante(800);p.setMonto(java.math.BigDecimal.TEN);
        p.setMetodoPago("TARJETA");p.setCodigoOperacion(codigo);p.setIdCapturaExterna("CAP-"+codigo);
        p.setFechaPago(fecha);p.setEstado("RECHAZADO");p.setActivo(activo);p.setFechaBorrado(activo?null:java.time.LocalDateTime.now(clock));
        return pagos.guardar(p);
    }
    @org.junit.jupiter.api.Test void capturaExternaExistenteYAusente(){
        var pago=rechazo("CAPTURA",java.time.LocalDateTime.now(clock),true);
        assertEquals(pago.getIdPago(),pagos.findByIdCapturaExterna("CAP-CAPTURA").orElseThrow().getIdPago());
        assertTrue(pagos.findByIdCapturaExterna("ausente").isEmpty());
    }
    @org.junit.jupiter.api.Test void rechazosFiltranActivosComprobanteFechaInclusivaYOrden(){
        var corte=java.time.LocalDateTime.of(2026,10,1,10,0);
        rechazo("POST",corte.plusMinutes(1),true);
        rechazo("PRE",corte.minusSeconds(1),true);
        rechazo("LIMITE",corte,true);
        rechazo("INACTIVO",corte.plusSeconds(5),false);
        var otro=rechazo("OTRO",corte.plusSeconds(10),true);
        jdbc.update("UPDATE pago SET id_comprobante=NULL,id_valorizacion=NULL WHERE id_pago=?",otro.getIdPago());
        assertEquals(java.util.List.of(corte,corte.plusMinutes(1)),pagos.findFechasRechazosDesde(800,corte));
        assertTrue(pagos.findFechasRechazosDesde(null,corte).isEmpty());
        assertEquals(3,pagos.findFechasRechazosDesde(800,null).size());
    }
    @org.junit.jupiter.api.Test void codigoPublicoExigeComprobanteActivo(){
        assertEquals(800,comprobantes.findByCodigoPago("fase0-codigo").orElseThrow().getIdComprobante());
        assertTrue(comprobantes.findByCodigoPago("ausente").isEmpty());
        jdbc.update("UPDATE comprobante SET activo=0,fecha_borrado=CURRENT_TIMESTAMP WHERE id_comprobante=800");
        assertTrue(comprobantes.findByCodigoPago("fase0-codigo").isEmpty());
    }
    @Autowired RegistroFinancieroPorOrigen registro;
    @org.junit.jupiter.api.Test void registroPorOrigenRechazaAusenciaDeTxYTxSoloLectura(){
        var c=new RegistroFinancieroPorOrigen.Compra(100,1,java.time.LocalDate.now(clock),"Factura","F1",java.math.BigDecimal.TEN);
        var n=new RegistroFinancieroPorOrigen.Planilla(100,1,java.time.LocalDate.now(clock),java.time.LocalDate.now(clock),"Ana",1,java.math.BigDecimal.TEN);
        var p=new RegistroFinancieroPorOrigen.PagoAprobado(100,1,java.time.LocalDate.now(clock),"Pago",java.math.BigDecimal.TEN);
        assertThrows(IllegalStateException.class,()->registro.registrarCompra(c));
        assertThrows(IllegalStateException.class,()->registro.registrarPlanilla(n));
        assertThrows(IllegalStateException.class,()->registro.registrarPagoAprobado(p));
        var lectura=new TransactionTemplate(txManager);lectura.setReadOnly(true);
        lectura.executeWithoutResult(status->assertThrows(IllegalStateException.class,()->registro.registrarCompra(c)));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM egreso",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM ingreso",Integer.class));
    }
    @org.junit.jupiter.api.Test void registroPorOrigenParticipaEnRollbackExterior(){
        new TransactionTemplate(txManager).executeWithoutResult(status->{
            var compra=compraPort.guardarCompraConDetalles(cabecera(),java.util.List.of(detalle(300,"25.00")));
            var pago=rechazo("ORIGEN",java.time.LocalDateTime.now(clock),true);
            var fecha=java.time.LocalDate.now(clock).minusDays(2);
            jdbc.update("INSERT INTO cierre_planilla(id_cierre,id_obra,fecha_inicio_periodo,fecha_fin_periodo,fecha_cierre,monto_total,id_usuario,activo) VALUES(600,100,?,?,?,10,1,1)",fecha,fecha,java.time.LocalDateTime.now(clock));
            var idCompra=registro.registrarCompra(new RegistroFinancieroPorOrigen.Compra(100,compra.getIdCompra(),fecha,"Factura","F1",java.math.BigDecimal.TEN));
            var idPlanilla=registro.registrarPlanilla(new RegistroFinancieroPorOrigen.Planilla(100,600,fecha,fecha,"Ana",1,java.math.BigDecimal.TEN));
            var idPago=registro.registrarPagoAprobado(new RegistroFinancieroPorOrigen.PagoAprobado(100,pago.getIdPago(),fecha,"Pago",java.math.BigDecimal.TEN));
            assertNotNull(idCompra);assertNotNull(idPlanilla);assertNotNull(idPago);
            assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM egreso",Integer.class));
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM ingreso",Integer.class));
            status.setRollbackOnly();
        });
        for(String tabla:new String[]{"egreso","ingreso","compra_material","cierre_planilla","pago"})
            assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM "+tabla,Integer.class),tabla);
    }
    @Autowired com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarPlanillaUseCase planillas;
    @Autowired com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarAsistenciaUseCase asistencias;
    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean AsistenciaPort asistenciaPort;
    private static final com.sigoc.sigoc_web.domain.models.UsuarioSesion CONT=new com.sigoc.sigoc_web.domain.models.UsuarioSesion(4,"cont","Contador",com.sigoc.sigoc_web.domain.models.RolSistema.CONTADOR,false);
    @org.junit.jupiter.api.Test void cierresConcurrentesConservanUnCierreYDosEgresos() throws Exception {
        var fecha=java.time.LocalDate.now(clock).minusDays(2);
        var inicio=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        java.util.concurrent.Callable<Boolean> cerrar=()->{
            assertTrue(inicio.await(5,TimeUnit.SECONDS));
            try{planillas.cerrar(CONT,100,fecha,fecha);return true;}
            catch(com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException e){return false;}
        };
        try{
            var uno=pool.submit(cerrar);var dos=pool.submit(cerrar);inicio.countDown();
            assertEquals(1,(uno.get(10,TimeUnit.SECONDS)?1:0)+(dos.get(10,TimeUnit.SECONDS)?1:0));
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM cierre_planilla",Integer.class));
            assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM egreso",Integer.class));
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
    /** La asistencia confirma primero; el cierre espera el mismo lock de obra y la incluye. */
    @org.junit.jupiter.api.Test void asistenciaYCierreConcurrentesIncluyenLaAsistenciaConfirmada() throws Exception {
        var hasta=java.time.LocalDate.now(clock).minusDays(2);var desde=hasta.minusDays(1);
        var consultada=new CountDownLatch(1);var continuar=new CountDownLatch(1);var cierreIniciado=new CountDownLatch(1);
        org.mockito.Mockito.doAnswer(i->{
            boolean cerrada=(boolean)i.callRealMethod();assertFalse(cerrada);consultada.countDown();
            assertTrue(continuar.await(10,TimeUnit.SECONDS));return cerrada;
        }).when(asistenciaPort).estaEnPeriodoCerrado(100,desde);
        var pool=Executors.newFixedThreadPool(2);
        try{
            var nueva=pool.submit(()->asistencias.registrar(new com.sigoc.sigoc_web.domain.models.UsuarioSesion(2,"res","Residente",com.sigoc.sigoc_web.domain.models.RolSistema.RESIDENTE,false),500,100,desde,java.time.LocalTime.of(8,0),null,"PRESENTE"));
            assertTrue(consultada.await(5,TimeUnit.SECONDS));
            var cierre=pool.submit(()->{cierreIniciado.countDown();return planillas.cerrar(CONT,100,desde,hasta);});
            assertTrue(cierreIniciado.await(5,TimeUnit.SECONDS));
            assertThrows(TimeoutException.class,()->cierre.get(250,TimeUnit.MILLISECONDS));
            continuar.countDown();assertNotNull(nueva.get(10,TimeUnit.SECONDS).getIdAsistencia());
            assertEquals(0,new java.math.BigDecimal("300.00").compareTo(cierre.get(10,TimeUnit.SECONDS).getMontoTotal()));
            assertEquals(3,jdbc.queryForObject("SELECT COUNT(*) FROM asistencia",Integer.class));
            assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM egreso",Integer.class));
            assertEquals(0,new java.math.BigDecimal("300.00").compareTo(jdbc.queryForObject("SELECT SUM(monto) FROM egreso",java.math.BigDecimal.class)));
        }finally{continuar.countDown();pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
    @org.junit.jupiter.api.Test void ioSuspendeYRestauraLaTransaccionExteriorInclusoSiFalla(){
        new TransactionTemplate(txManager).executeWithoutResult(status->{
            long conexion=jdbc.queryForObject("SELECT CONNECTION_ID()",Long.class);
            assertEquals("fuera",transacciones.ejecutarSinTransaccion(()->{
                assertFalse(TransactionSynchronizationManager.isActualTransactionActive());return "fuera";
            }));
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            assertThrows(IllegalStateException.class,()->transacciones.ejecutarSinTransaccion(()->{
                assertFalse(TransactionSynchronizationManager.isActualTransactionActive());throw new IllegalStateException("I/O");
            }));
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals(conexion,jdbc.queryForObject("SELECT CONNECTION_ID()",Long.class));
        });
    }
}
