package com.sigoc.sigoc_web.infrastructure;

import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.*;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.GestionarConsumoUseCase;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.in.GestionarEgresoUseCase;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.PasswordHasherPort;
import com.sigoc.sigoc_web.modules.identidad.domain.services.CaptchaService;
import com.sigoc.sigoc_web.read.reportes.api.GenerarReporteUseCase;
import com.sigoc.sigoc_web.shared.kernel.exceptions.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.concurrent.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doReturn;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.DEFINED_PORT)
@Testcontainers
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class ControlGerencialMySqlIT {
    private static int puertoLibre(){try(var socket=new java.net.ServerSocket(0,0,java.net.InetAddress.getLoopbackAddress())){return socket.getLocalPort();}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}}
    private static final int PUERTO=puertoLibre();
    @Container static final MySQLContainer<?> MYSQL=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("control_gerencial");
    @DynamicPropertySource static void propiedades(DynamicPropertyRegistry r){
        MySqlPropiedadesPrueba.registrar(r,MYSQL);r.add("server.port",()->PUERTO);
        r.add("sigoc.web.base-url",()->"http://127.0.0.1:"+PUERTO);
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired GenerarReporteUseCase reportes;
    @Autowired com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosAnaliticaPort datosAnalitica;
    @Autowired GestionarConsumoUseCase consumos;
    @Autowired GestionarEgresoUseCase egresos;
    @Autowired GestionarAvanceUseCase avances;
    @Autowired GestionarPartidaUseCase partidas;
    @Autowired PasswordHasherPort hasher;
    @MockitoSpyBean CaptchaService captcha;
    @MockitoSpyBean com.sigoc.sigoc_web.modules.obras.infrastructure.adapters.PartidaJpaAdapter persistenciaPartidas;
    private static final UsuarioSesion GER=new UsuarioSesion(5,"fixture-usuario-5","Gerente",RolSistema.GERENTE,false);
    private static final UsuarioSesion RES=new UsuarioSesion(2,"fixture-usuario-2","Residente",RolSistema.RESIDENTE,false);
    private static final UsuarioSesion CONT=new UsuarioSesion(4,"fixture-usuario-4","Contador",RolSistema.CONTADOR,false);
    private LocalDate hoy;
    private static BigDecimal n(String s){return new BigDecimal(s);}
    @BeforeEach void datos(){
        MySqlLineaBaseDatos.reiniciar(jdbc,clock);hoy=LocalDate.now(clock);
        jdbc.update("UPDATE partida SET fecha_inicio_plan=?,fecha_fin_plan=?,critica=1 WHERE id_partida=200",hoy.minusDays(4),hoy.plusDays(5));
        jdbc.update("INSERT INTO partida_material(id_partida,id_material,cantidad_presupuestada,activo) VALUES(200,300,100,1)");
        jdbc.update("UPDATE material SET stock_actual=200 WHERE id_material=300");
        jdbc.update("INSERT INTO avance_partida(id_avance,id_partida,fecha_reporte,porcentaje_avance,metrado_ejecutado,id_usuario,activo) VALUES(210,200,?,40,40,2,1)",hoy);
    }
    private void costos(){
        jdbc.update("INSERT INTO cierre_planilla(id_cierre,id_obra,fecha_inicio_periodo,fecha_fin_periodo,monto_total,id_usuario) VALUES(910,100,?,?,100,4)",hoy.minusDays(2),hoy);
        jdbc.update("INSERT INTO egreso(id_egreso,id_obra,fecha,tipo_egreso,concepto,monto,id_cierre,id_partida) VALUES(920,100,?,'Planilla','Base de jornal',100,910,200)",hoy);
        jdbc.update("INSERT INTO egreso(id_egreso,id_obra,fecha,tipo_egreso,concepto,monto) VALUES(921,100,?,'Otro','Costo pendiente de imputación',100)",hoy);
    }
    @Test void evmUsaEgresosCompletosYCargaSocialSinDuplicarConsumos(){
        costos();jdbc.update("INSERT INTO consumo_material(id_partida,id_material,fecha_consumo,cantidad,id_usuario,activo) VALUES(200,300,?,20,2,1)",hoy);
        var o=reportes.tablero(GER,100,hoy).obras().getFirst();
        assertEquals(n("500.00"),o.indicadores().pv());assertEquals(n("400.00"),o.indicadores().ev());
        assertEquals(n("310.00"),o.indicadores().ac());assertEquals(n("100.00"),o.costosSinImputar());
        assertTrue(o.partidas().getFirst().indicadores().provisional());
        assertEquals(n("0.80000000"),o.indicadores().spi());
        assertEquals(50.0,datosAnalitica.obrasEnCurso(hoy).getFirst().avancePlanificadoPct(),0.001);
        assertTrue(datosAnalitica.obrasEnCurso(hoy).getFirst().planCompleto());
    }
    @Test void imputarConservaImporteActualizaCpiYAaditoriaSinCrearOtroEgreso(){
        costos();var antes=reportes.tablero(GER,100,hoy).global().ac();
        assertThrows(AccesoDenegadoException.class,()->egresos.imputar(GER,921,200));
        egresos.imputar(CONT,921,200);
        var o=reportes.tablero(GER,100,hoy).obras().getFirst();
        assertEquals(antes,o.indicadores().ac());assertEquals(n("0.00"),o.costosSinImputar());
        assertFalse(o.partidas().getFirst().indicadores().provisional());
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM egreso",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='IMPUTAR_EGRESO'",Integer.class));
        egresos.imputar(CONT,921,null);assertEquals(n("100.00"),reportes.tablero(GER,100,hoy).obras().getFirst().costosSinImputar());
    }
    @Test void coberturaYCompraRestanStockUnaVezYUsanSieteDias(){
        jdbc.update("UPDATE material SET stock_actual=4 WHERE id_material=300");
        jdbc.update("INSERT INTO consumo_material(id_partida,id_material,fecha_consumo,cantidad,id_usuario) VALUES(200,300,?,14,2)",hoy.minusDays(2));
        var r=reportes.compras(GER,null,hoy);var m=r.materiales().getFirst();
        assertEquals(n("2.00"),m.diasCobertura());assertEquals(n("86.00"),m.demandaPendiente());
        assertEquals(n("82.00"),m.cantidadComprar());assertEquals(n("410.00"),r.totalSoles());
        assertThrows(ReglaNegocioException.class,()->reportes.compras(GER,null,hoy.minusDays(1)));
    }
    @Test void demandaExcluyeCompletadasYPartidasPosterioresACatorceDias(){
        jdbc.update("UPDATE partida SET fecha_inicio_plan=?,fecha_fin_plan=? WHERE id_partida=200",hoy.plusDays(15),hoy.plusDays(20));
        jdbc.update("DELETE FROM avance_partida");
        assertEquals(n("0.00"),reportes.compras(GER,null,hoy).materiales().getFirst().demandaPendiente());
        jdbc.update("UPDATE partida SET fecha_inicio_plan=?,fecha_fin_plan=? WHERE id_partida=200",hoy,hoy.plusDays(10));
        avances.registrarMetrado(RES,200,hoy,n("100"),"Finalizada");
        assertEquals(n("0.00"),reportes.compras(GER,null,hoy).materiales().getFirst().demandaPendiente());
    }
    @Test void sobreconsumoExigeAutorizacionVigenteYAcumuladaDelGerente(){
        assertThrows(ReglaNegocioException.class,()->consumos.registrar(RES,300,200,hoy,n("110")));
        assertThrows(AccesoDenegadoException.class,()->consumos.autorizar(RES,200,300,n("120"),hoy.plusDays(1),"Mayor necesidad"));
        assertThrows(ReglaNegocioException.class,()->consumos.autorizar(GER,200,300,n("120"),hoy.minusDays(1),"Caducada"));
        consumos.autorizar(GER,200,300,n("120"),hoy.plusDays(1),"Mayor necesidad verificada en campo");
        var r=consumos.registrar(RES,300,200,hoy,n("110"));
        assertTrue(r.alertaSobreconsumo());assertEquals(n("70.00"),r.desvioPorcentual());
        assertThrows(ReglaNegocioException.class,()->consumos.registrar(RES,300,200,hoy,n("11")));
        assertEquals(n("90.00"),jdbc.queryForObject("SELECT stock_actual FROM material WHERE id_material=300",BigDecimal.class));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_evento WHERE accion='AUTORIZAR_SOBRECONSUMO'",Integer.class));
    }
    @Test void motivoMaximoSeAuditaYLimiteSeNormalizaAntesDeValidar(){
        assertThrows(ReglaNegocioException.class,()->consumos.autorizar(GER,200,300,n("100.001"),hoy,"No supera el presupuesto redondeado"));
        String motivo="m".repeat(300);
        consumos.autorizar(GER,200,300,n("101"),hoy,motivo);
        String detalle=jdbc.queryForObject("SELECT detalle FROM auditoria_evento WHERE accion='AUTORIZAR_SOBRECONSUMO'",String.class);
        assertTrue(detalle.length()<=500);assertTrue(detalle.endsWith(motivo));
        assertThrows(ReglaNegocioException.class,()->consumos.autorizar(GER,200,300,n("102"),hoy,"m".repeat(301)));
    }

    @Test void metradoUsaPlanActualTrasUnaEdicionConcurrente() throws Exception {
        jdbc.update("DELETE FROM avance_partida");
        var leido=new CountDownLatch(1);var continuar=new CountDownLatch(1);
        org.mockito.Mockito.doAnswer(invocacion->{
            Object resultado=invocacion.callRealMethod();
            if(Thread.currentThread().getName().equals("metrado-lectura-control")){
                leido.countDown();assertTrue(continuar.await(15,TimeUnit.SECONDS));
            }
            return resultado;
        }).when(persistenciaPartidas).findById(200);
        var pool=Executors.newSingleThreadExecutor(r->new Thread(r,"metrado-lectura-control"));
        try {
            var registro=pool.submit(()->avances.registrarMetrado(RES,200,hoy,n("100"),"Lectura concurrente"));
            assertTrue(leido.await(10,TimeUnit.SECONDS));
            partidas.guardar(RES,200,100,"Partida F0","m2",n("200"),n("100"));
            continuar.countDown();
            assertEquals(n("50.00"),registro.get(20,TimeUnit.SECONDS).avance().getPorcentajeAvance());
        } finally {continuar.countDown();pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }

    @Test void dosSalidasConcurrentesNoSobrepasanPresupuesto() throws Exception {
        var salir=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> tarea=()->{assertTrue(salir.await(5,TimeUnit.SECONDS));try{consumos.registrar(RES,300,200,hoy,n("70"));return true;}catch(ReglaNegocioException ex){return false;}};
            var a=pool.submit(tarea);var b=pool.submit(tarea);salir.countDown();
            assertEquals(1,(a.get(20,TimeUnit.SECONDS)?1:0)+(b.get(20,TimeUnit.SECONDS)?1:0));
            assertEquals(n("70.00"),jdbc.queryForObject("SELECT SUM(cantidad) FROM consumo_material",BigDecimal.class));
        } finally {pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
    }
    @Test void metradoYFechasCriticasPersistenConCompatibilidadPorcentual(){
        var r=avances.registrarMetrado(RES,200,hoy,n("55"),"Medido");
        assertEquals(n("55.00"),r.avance().getPorcentajeAvance());
        assertEquals(0,n("55").compareTo(avances.listar(GER,200,null).getFirst().getMetradoEjecutado()));
        avances.registrar(RES,200,hoy,n("60"),"Entrada compatible");
        partidas.programar(GER,200,100,hoy.minusDays(9),hoy.minusDays(1),true);
        var proyeccion=avances.proyectar(GER,100);assertTrue(proyeccion.diasImpacto()>0);
        assertEquals(proyeccion.diasImpacto(),reportes.tablero(GER,100,hoy).obras().getFirst().diasImpactoCritico());
        assertThrows(ReglaNegocioException.class,()->partidas.guardar(RES,200,100,"Alterada","m2",n("200"),n("100")));
    }
    @Test void restriccionesSqlMantienenIdentidadDeObraEnImputacion(){
        costos();jdbc.update("INSERT INTO obra(id_obra,nombre,cliente,presupuesto_total,fecha_inicio_plan,fecha_fin_plan,estado) VALUES(101,'Otra','Cliente',1000,?,?,'En Ejecución')",hoy.minusDays(5),hoy.plusDays(5));
        jdbc.update("INSERT INTO partida(id_partida,id_obra,nombre,unidad_medida,metrado_planificado,peso_presupuestal) VALUES(201,101,'Ajena','m2',100,100)");
        assertThrows(ReglaNegocioException.class,()->egresos.imputar(CONT,921,201));
        var ex=assertThrows(DataAccessException.class,()->jdbc.update("UPDATE egreso SET id_partida=201 WHERE id_egreso=921"));
        assertEquals(1452,((java.sql.SQLException)ex.getRootCause()).getErrorCode());
    }
    @Test void navegadorGerencialCspLocalMetradoImputacionYMoviles() throws Exception {
        costos();
        jdbc.update("UPDATE material SET stock_actual=4 WHERE id_material=300");
        jdbc.update("INSERT INTO consumo_material(id_partida,id_material,fecha_consumo,cantidad,id_usuario) VALUES(200,300,?,14,2)",hoy.minusDays(2));
        doReturn("CTRL42").when(captcha).generar();
        String hash=hasher.hash("PruebaControlabc9");
        jdbc.update("UPDATE usuario SET contrasena_hash=? WHERE id_usuario IN (2,4,5)",hash);
        Path log=Path.of("target/control-gerencial-browser.log");
        var builder=new ProcessBuilder("node","scripts/control-gerencial-browser.cjs").redirectErrorStream(true).redirectOutput(log.toFile());
        builder.environment().put("SIGOC_BROWSER_BASE_URL","http://127.0.0.1:"+PUERTO);
        Process proceso=builder.start();
        try {
            assertTrue(proceso.waitFor(180,TimeUnit.SECONDS),"Timeout navegador de control");
            assertEquals(0,proceso.exitValue(),()->{try{return Files.readString(log);}catch(Exception e){return e.toString();}});
        } finally {
            if(proceso.isAlive()){proceso.descendants().forEach(ProcessHandle::destroyForcibly);proceso.destroyForcibly();proceso.waitFor(5,TimeUnit.SECONDS);}
        }
    }
}
