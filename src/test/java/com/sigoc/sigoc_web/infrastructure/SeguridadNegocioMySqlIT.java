package com.sigoc.sigoc_web.infrastructure;

import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.*;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.*;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.in.GestionarEgresoUseCase;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.IntentosLoginPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.*;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.*;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.IntentosPago;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@SpringBootTest(properties="sigoc.pago.modo-captura=DURABLE")
@Testcontainers
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class SeguridadNegocioMySqlIT {
    @Container static final MySQLContainer<?> MYSQL=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("seguridad_negocio");
    @DynamicPropertySource static void props(DynamicPropertyRegistry r){MySqlPropiedadesPrueba.registrar(r,MYSQL);}
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired GestionarPartidaUseCase partidas;
    @Autowired GestionarAvanceUseCase avances;
    @Autowired GestionarObraUseCase obras;
    @Autowired GestionarAsistenciaUseCase asistencias;
    @Autowired GestionarPlanillaUseCase planillas;
    @Autowired GestionarEgresoUseCase egresos;
    @Autowired GestionarValorizacionUseCase valorizaciones;
    @Autowired IntentosLoginPort intentosLogin;
    @Autowired PagoPort pagos;
    @Autowired com.sigoc.sigoc_web.modules.obras.api.ConsultaObrasApi consultaObras;
    @Autowired ValorizacionPort valores;
    @Autowired TipoCambioPort tipoCambio;
    @Autowired TransaccionPort transacciones;
    @Autowired com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsultaEnlacePagable enlaces;
    @Autowired IntentosPago intentos;
    @Autowired com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsolidacionPago consolidacion;
    @Autowired com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort auditoria;
    @Autowired ComprobantePort registrosComprobantes;
    @Autowired ProcesarPagoExternoUseCase externo;
    @Autowired GestionarCobranzaUseCase cobranza;
    @Autowired GestionarComprobanteUseCase comprobantes;
    @Autowired PlatformTransactionManager txManager;
    @MockitoBean PasarelaPagoExternaPort pasarela;
    static final UsuarioSesion RES=new UsuarioSesion(2,"res","Residente",RolSistema.RESIDENTE,false);
    static final UsuarioSesion CONT=new UsuarioSesion(4,"cont","Contador",RolSistema.CONTADOR,false);
    static final UsuarioSesion GER=new UsuarioSesion(5,"ger","Gerente",RolSistema.GERENTE,false);
    @BeforeEach void datos(){
        MySqlLineaBaseDatos.reiniciar(jdbc,clock);MySqlLineaBaseDatos.comprobante(jdbc,clock);
        jdbc.update("DELETE FROM intento_login");
        jdbc.update("UPDATE tipo_cambio SET valor=3.7500 WHERE moneda_origen='USD' AND moneda_destino='PEN'");
        when(pasarela.nombreProveedor()).thenReturn("PAYPAL_SANDBOX");
        when(pasarela.estaHabilitada()).thenReturn(true);
        when(pasarela.capturarOrden(anyString())).thenReturn(new PasarelaPagoExternaPort.ResultadoCaptura(true,"CAP-SEG",new BigDecimal("31.47"),"USD","COMPLETED"));
    }
    private boolean ejecutarEsperandoRegla(Runnable r){try{r.run();return true;}catch(ReglaNegocioException ex){return false;}}
    @Test void partidasConcurrentesNoSuperanCienPorCiento() throws Exception {
        jdbc.update("UPDATE partida SET peso_presupuestal=0.01 WHERE id_partida=200");
        var inicio=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try{
            Callable<Boolean> tarea=()->{assertTrue(inicio.await(5,TimeUnit.SECONDS));return ejecutarEsperandoRegla(()->partidas.guardar(RES,null,100,"Concurrente","m2",BigDecimal.TEN,new BigDecimal("50")));};
            var a=pool.submit(tarea);var b=pool.submit(tarea);inicio.countDown();
            assertEquals(1,(a.get(15,TimeUnit.SECONDS)?1:0)+(b.get(15,TimeUnit.SECONDS)?1:0));
            assertEquals(0,new BigDecimal("50.01").compareTo(jdbc.queryForObject("SELECT SUM(peso_presupuestal) FROM partida WHERE activo=1 AND id_obra=100",BigDecimal.class)));
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
    @Test void avancesConcurrentesConservanOrdenNoDecreciente() throws Exception {
        var inicio=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);var fecha=LocalDate.now(clock);
        try{
            var a=pool.submit(()->{assertTrue(inicio.await(5,TimeUnit.SECONDS));return ejecutarEsperandoRegla(()->avances.registrar(RES,200,fecha,new BigDecimal("80"),"alto"));});
            var b=pool.submit(()->{assertTrue(inicio.await(5,TimeUnit.SECONDS));return ejecutarEsperandoRegla(()->avances.registrar(RES,200,fecha,new BigDecimal("20"),"bajo"));});
            inicio.countDown();assertTrue(a.get(15,TimeUnit.SECONDS));b.get(15,TimeUnit.SECONDS);
            var porcentajes=jdbc.queryForList("SELECT porcentaje_avance FROM avance_partida WHERE id_partida=200 ORDER BY id_avance",BigDecimal.class);
            assertEquals(0,new BigDecimal("80").compareTo(porcentajes.getLast()));
            for(int i=1;i<porcentajes.size();i++)assertTrue(porcentajes.get(i).compareTo(porcentajes.get(i-1))>=0);
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
    @Test void cierreConfirmadoImpideAsistenciaPosterior(){
        var fecha=LocalDate.now(clock).minusDays(2);planillas.cerrar(CONT,100,fecha.minusDays(1),fecha);
        assertThrows(ReglaNegocioException.class,()->asistencias.registrar(RES,500,100,fecha.minusDays(1),LocalTime.of(8,0),null,"PRESENTE"));
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM asistencia",Integer.class));
    }
    @Test void egresoEsperaElCierreConcurrenteYRevalidaOperabilidad() throws Exception {
        var pool=Executors.newSingleThreadExecutor();var iniciada=new CountDownLatch(1);
        @SuppressWarnings("unchecked") Future<Boolean>[] pendiente=new Future[1];
        try{
            new TransactionTemplate(txManager).executeWithoutResult(status->{
                obras.cerrar(GER,100);
                pendiente[0]=pool.submit(()->{iniciada.countDown();return ejecutarEsperandoRegla(()->egresos.registrar(CONT,100,LocalDate.now(clock),"No permitido",BigDecimal.TEN));});
                try{assertTrue(iniciada.await(5,TimeUnit.SECONDS));}catch(InterruptedException ex){throw new AssertionError(ex);}
                assertThrows(TimeoutException.class,()->pendiente[0].get(250,TimeUnit.MILLISECONDS));
            });
            assertFalse(pendiente[0].get(10,TimeUnit.SECONDS));
            assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM egreso",Integer.class));
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
    @Test void contadorDeLoginNoPierdeIncrementosConcurrentes() throws Exception {
        var pool=Executors.newFixedThreadPool(8);var inicio=new CountDownLatch(1);var tareas=new ArrayList<Future<Integer>>();
        try{
            for(int i=0;i<24;i++)tareas.add(pool.submit(()->{assertTrue(inicio.await(5,TimeUnit.SECONDS));return intentosLogin.registrarFallo("login-atomico");}));
            inicio.countDown();var resultados=new HashSet<Integer>();for(var t:tareas)resultados.add(t.get(15,TimeUnit.SECONDS));
            assertEquals(24,resultados.size());assertTrue(resultados.contains(24));
            assertEquals(24,jdbc.queryForObject("SELECT fallos FROM intento_login WHERE clave_login='login-atomico'",Integer.class));
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
    @Test void rechazosDeUnOrigenNoBloqueanAlOtro(){
        var a=new IntentosPago(pagos,clock,72,()->"a".repeat(64));
        var b=new IntentosPago(pagos,clock,72,()->"b".repeat(64));
        for(int i=0;i<5;i++)a.registrarIntentoRechazado(100,700,800,new BigDecimal("118"),"TARJETA","SIMULADA",null,null,new BigDecimal("118"),"PEN",null,"VISA","0002","Rechazo sintético");
        var comp=registrosComprobantes.findById(800).orElseThrow();
        assertTrue(a.estadoIntentos(comp,LocalDateTime.now(clock)).bloqueado());
        assertFalse(b.estadoIntentos(comp,LocalDateTime.now(clock)).bloqueado());
        assertEquals(5,jdbc.queryForObject("SELECT COUNT(*) FROM pago WHERE clave_origen=?",Integer.class,"a".repeat(64)));
    }
    @Test void ordenNoAcreditadaNoDejaReservaNiLlamaCaptura(){
        doThrow(new ReglaNegocioException("Orden ajena")).when(pasarela).verificarVinculoOrden(anyString(),anyString(),any());
        assertThrows(ReglaNegocioException.class,()->externo.capturarPublico("fase0-codigo","ORD-AJENA"));
        verify(pasarela,never()).capturarOrden(anyString());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM tentativa_captura",Integer.class));
        assertEquals("EMITIDO",jdbc.queryForObject("SELECT estado FROM comprobante WHERE id_comprobante=800",String.class));
    }
    @Test void enlaceImpagoExpiradoNoExponeDetalleNiPdf(){
        jdbc.update("UPDATE comprobante SET vence_el=? WHERE id_comprobante=800",LocalDateTime.now(clock).minusSeconds(1));
        assertThrows(ReglaNegocioException.class,()->cobranza.consultarEnlacePublico("fase0-codigo"));
        assertThrows(ReglaNegocioException.class,()->comprobantes.generarPdfPublico("fase0-codigo"));
    }
    @Test void replayPublicoExpiradoNoRecapturaNiDuplicaIngreso(){
        externo.capturarPublico("fase0-codigo","ORD-VALIDA");
        jdbc.update("UPDATE comprobante SET vence_el=? WHERE id_comprobante=800",LocalDateTime.now(clock).minusSeconds(1));
        assertThrows(ReglaNegocioException.class,()->externo.capturarPublico("fase0-codigo","ORD-VALIDA"));
        verify(pasarela,times(1)).capturarOrden("ORD-VALIDA");
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM ingreso",Integer.class));
    }
    @Test void asistenciaRespetaIngresoLaboralYCronograma(){
        var hoy=LocalDate.now(clock);
        jdbc.update("UPDATE empleado SET fecha_ingreso=? WHERE id_empleado=500",hoy.plusDays(1));
        assertThrows(ReglaNegocioException.class,()->asistencias.registrar(RES,500,100,hoy,null,null,"FALTA"));
        jdbc.update("UPDATE empleado SET fecha_ingreso=? WHERE id_empleado=500",hoy.minusYears(1));
        jdbc.update("UPDATE obra SET fecha_fin_plan=? WHERE id_obra=100",hoy.minusDays(1));
        assertThrows(ReglaNegocioException.class,()->asistencias.registrar(RES,500,100,hoy,null,null,"FALTA"));
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM asistencia",Integer.class));
    }
    @Test void obraFinalizadaNoPermiteBorrarPartidaNiMaterialPresupuestado(){
        var pm=partidas.asignarMaterial(RES,200,300,BigDecimal.TEN);
        obras.cerrar(GER,100);
        assertThrows(ReglaNegocioException.class,()->partidas.eliminar(RES,200));
        assertThrows(ReglaNegocioException.class,()->partidas.eliminarMaterial(RES,pm.getIdPartidaMaterial()));
        assertEquals(1,jdbc.queryForObject("SELECT activo FROM partida WHERE id_partida=200",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT activo FROM partida_material WHERE id_partida_material=?",Integer.class,pm.getIdPartidaMaterial()));
    }
    @Test void rn22NoPermiteExcesoNiDeCincoCentimos(){
        jdbc.update("UPDATE valorizacion SET subtotal=100.05 WHERE id_valorizacion=700");
        jdbc.update("INSERT INTO avance_partida(id_partida,fecha_reporte,porcentaje_avance,id_usuario,activo) VALUES(200,?,100,2,1)",LocalDate.now(clock));
        assertThrows(ReglaNegocioException.class,()->valorizaciones.registrar(RES,100,LocalDate.now(clock).minusDays(1),LocalDate.now(clock),LocalDate.now(clock)));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM valorizacion",Integer.class));
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans={false,true})
    void legacyInciertoConfirmaReservaSinRechazoFalso(boolean timeout){
        if(timeout)when(pasarela.capturarOrden("ORD-LEGACY")).thenThrow(new IllegalStateException("Red sintética"));
        else when(pasarela.capturarOrden("ORD-LEGACY")).thenReturn(PasarelaPagoExternaPort.ResultadoCaptura.desconocido("Sin confirmación"));
        var legacy=new com.sigoc.sigoc_web.modules.cobranza.application.usecases.ProcesarPagoExterno(pagos,consultaObras,valores,registrosComprobantes,tipoCambio,pasarela,transacciones,clock,auditoria,enlaces,intentos,consolidacion);
        assertThrows(ReglaNegocioException.class,()->legacy.capturarPublico("fase0-codigo","ORD-LEGACY"));
        assertEquals("PENDIENTE_CAPTURA",jdbc.queryForObject("SELECT estado FROM comprobante WHERE id_comprobante=800",String.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM pago",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM ingreso",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='CAPTURA_LEGACY_INCIERTA'",Integer.class));
    }
    @Test void cotizacionModificadaTrasAcreditarOrdenNoReservaNiCaptura(){
        doAnswer(i->{jdbc.update("UPDATE tipo_cambio SET valor=4 WHERE moneda_origen='USD' AND moneda_destino='PEN'");return null;})
                .when(pasarela).verificarVinculoOrden(anyString(),anyString(),any());
        assertThrows(ReglaNegocioException.class,()->externo.capturarPublico("fase0-codigo","ORD-COTIZACION"));
        verify(pasarela,never()).capturarOrden(anyString());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM tentativa_captura",Integer.class));
        assertEquals("EMITIDO",jdbc.queryForObject("SELECT estado FROM comprobante WHERE id_comprobante=800",String.class));
    }
}
