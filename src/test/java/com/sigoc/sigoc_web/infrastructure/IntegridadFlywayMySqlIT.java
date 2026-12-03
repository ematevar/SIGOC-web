package com.sigoc.sigoc_web.infrastructure;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.Clock;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class IntegridadFlywayMySqlIT {
    @Container static final MySQLContainer<?> MYSQL=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("sigoc_integridad");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r) { MySqlPropiedadesPrueba.registrar(r,MYSQL); }
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @BeforeEach void datos() {
        MySqlLineaBaseDatos.reiniciar(jdbc,clock); MySqlLineaBaseDatos.comprobante(jdbc,clock);
        jdbc.update("INSERT INTO compra_material(id_compra,id_proveedor,tipo_comprobante,fecha_compra,numero_comprobante,total) VALUES(600,400,'Factura',CURRENT_DATE,'INTEGRIDAD',10)");
        jdbc.update("INSERT INTO cierre_planilla(id_cierre,id_obra,fecha_inicio_periodo,fecha_fin_periodo,monto_total,id_usuario) VALUES(650,100,'2026-01-01','2026-01-31',10,1)");
        jdbc.update("INSERT INTO obra(id_obra,nombre,cliente,presupuesto_total,fecha_inicio_plan,fecha_fin_plan) VALUES(101,'Otra','Manual',1000,'2026-01-01','2026-12-31')");
    }
    private void rechazo(String label,int code,String sql) throws Exception {
        try(var c=DriverManager.getConnection(MYSQL.getJdbcUrl(),MYSQL.getUsername(),MYSQL.getPassword());var s=c.createStatement()) {
            SQLException ex=assertThrows(SQLException.class,()->s.executeUpdate(sql));
            assertEquals(code,ex.getErrorCode(),ex.getMessage());
            System.out.println("[GATE-2 SQL] "+label+" rechazado; SQLState="+ex.getSQLState()+"; MySQL="+ex.getErrorCode());
        }
    }
    @Test void asistenciaActivaUnicaYVariasBajasHistoricas() throws Exception {
        rechazo("asistencia activa duplicada",1062,"INSERT INTO asistencia(id_empleado,id_obra,fecha,estado) SELECT id_empleado,id_obra,fecha,estado FROM asistencia LIMIT 1");
        jdbc.update("UPDATE asistencia SET activo=0,fecha_borrado=NOW() WHERE id_empleado=500");
        jdbc.update("INSERT INTO asistencia(id_empleado,id_obra,fecha,estado,activo,fecha_borrado) SELECT id_empleado,id_obra,fecha,estado,0,NOW() FROM asistencia WHERE id_empleado=500 LIMIT 1");
        jdbc.update("INSERT INTO asistencia(id_empleado,id_obra,fecha,estado) SELECT id_empleado,id_obra,fecha,estado FROM asistencia WHERE id_empleado=500 LIMIT 1");
        assertEquals(3,jdbc.queryForObject("SELECT COUNT(*) FROM asistencia WHERE id_empleado=500",Integer.class));
    }
    private String egreso(String suffix) { return "INSERT INTO egreso(id_obra,fecha,tipo_egreso,concepto,monto,id_compra,id_cierre,activo,fecha_borrado) VALUES(100,CURRENT_DATE,"+suffix+")"; }
    @Test void egresoCompraUnicoSinImpedirHistoricos() throws Exception {
        jdbc.update(egreso("'Material','Compra',10,600,NULL,1,NULL"));
        rechazo("egreso duplicado por compra",1062,egreso("'Material','Compra',10,600,NULL,1,NULL"));
        jdbc.update("UPDATE egreso SET activo=0,fecha_borrado=NOW() WHERE id_compra=600");
        jdbc.update(egreso("'Material','Historico',10,600,NULL,0,NOW()"));
        jdbc.update(egreso("'Material','Nuevo',10,600,NULL,1,NULL"));
        assertEquals(3,jdbc.queryForObject("SELECT COUNT(*) FROM egreso WHERE id_compra=600",Integer.class));
    }
    @Test void origenEgresoExclusivoYCoherente() throws Exception {
        rechazo("egreso con compra y cierre",3819,egreso("'Material','Ambiguo',10,600,650,1,NULL"));
        rechazo("tipo de egreso incoherente",3819,egreso("'Otro','Incoherente',10,600,NULL,1,NULL"));
        jdbc.update(egreso("'Planilla','Planilla',10,NULL,650,1,NULL"));
        jdbc.update(egreso("'Otro','Manual',10,NULL,NULL,1,NULL"));
    }
    @Test void pagoRechazaObraOValorizacionContradictorias() throws Exception {
        rechazo("pago de otra obra",1452,"INSERT INTO pago(id_obra,id_valorizacion,id_comprobante,monto,metodo_pago,codigo_operacion,fecha_pago) VALUES(101,700,800,118,'EFECTIVO','OTRA',NOW())");
        rechazo("referencia parcial de pago",3819,"INSERT INTO pago(id_obra,id_valorizacion,monto,metodo_pago,codigo_operacion,fecha_pago) VALUES(100,700,118,'EFECTIVO','PARCIAL',NOW())");
        jdbc.update("INSERT INTO pago(id_pago,id_obra,monto,metodo_pago,codigo_operacion,fecha_pago) VALUES(902,100,10,'EFECTIVO','MANUAL',NOW())");
    }
    @Test void ingresoEsUnicaFuenteDelVinculoConPago() throws Exception {
        jdbc.update("INSERT INTO pago(id_pago,id_obra,id_valorizacion,id_comprobante,monto,metodo_pago,codigo_operacion,fecha_pago) VALUES(900,100,700,800,118,'EFECTIVO','CANONICO',NOW())");
        rechazo("ingreso de obra distinta",1452,"INSERT INTO ingreso(id_obra,id_pago,fecha,concepto,monto) VALUES(101,900,CURRENT_DATE,'Incorrecto',118)");
        rechazo("ingreso de importe distinto",1452,"INSERT INTO ingreso(id_obra,id_pago,fecha,concepto,monto) VALUES(100,900,CURRENT_DATE,'Incorrecto',117)");
        jdbc.update("INSERT INTO ingreso(id_obra,id_pago,fecha,concepto,monto) VALUES(100,900,CURRENT_DATE,'Correcto',118)");
        rechazo("segundo ingreso del mismo pago",1062,"INSERT INTO ingreso(id_obra,id_pago,fecha,concepto,monto) VALUES(100,900,CURRENT_DATE,'Duplicado',118)");
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='pago' AND COLUMN_NAME='id_ingreso_generado'",Integer.class));
    }
    @Test void subtotalExactoYRedondeoMonetario() throws Exception {
        rechazo("subtotal desfasado",3819,"INSERT INTO detalle_compra(id_compra,id_material,cantidad,precio_unitario,subtotal) VALUES(600,300,2,10,999)");
        jdbc.update("INSERT INTO detalle_compra(id_compra,id_material,cantidad,precio_unitario,subtotal) VALUES(600,300,1.23,4.56,5.61)");
    }
    @Test void bajasLogicasExigenFechaCoherente() throws Exception {
        rechazo("baja sin fecha",3819,"UPDATE material SET activo=0 WHERE id_material=300");
        rechazo("activo con fecha de baja",3819,"UPDATE material SET fecha_borrado=NOW() WHERE id_material=300");
        jdbc.update("UPDATE material SET activo=0,fecha_borrado=NOW() WHERE id_material=300");
    }
    @Test void controlesDurablesSeConservan() throws Exception {
        assertEquals(3,jdbc.queryForObject("SELECT COUNT(DISTINCT INDEX_NAME) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='tentativa_captura' AND INDEX_NAME IN ('uq_tentativa_abierta','uq_tentativa_orden','uq_tentativa_captura')",Integer.class));
        rechazo("importe durable negativo",3819,"INSERT INTO tentativa_captura(id_tentativa,id_comprobante,id_valorizacion,id_obra,serie_numero,proveedor,id_orden_externa,total_pen,monto_usd,tipo_cambio,estado,creada,actualizada) VALUES(UUID(),800,700,100,'CV01-800','TEST','NEGATIVO',-1,1,1,'RESERVADA',NOW(),NOW())");
    }
    @Test void usuarioAplicativoAppendOnlyYArranqueSeparado() throws Exception {
        String app="App-Gate2-Sintetica-2026!",migrator="Migrator-Gate2-Sintetica-2026!";
        String provision="SET @sigoc_app_password='"+app+"'; SET @sigoc_migrator_password='"+migrator+"'; USE sigoc_integridad;\n"+Files.readString(Path.of("sql/admin/aprovisionar_usuarios.sql"));
        var result=MYSQL.execInContainer("env","MYSQL_PWD="+MYSQL.getPassword(),"mysql","--user=root","--execute="+provision);
        assertEquals(0,result.getExitCode(),result.getStderr());
        var repetir=MYSQL.execInContainer("env","MYSQL_PWD="+MYSQL.getPassword(),"mysql","--user=root","--execute="+provision);
        assertNotEquals(0,repetir.getExitCode(),"No deben heredarse grants de cuentas preexistentes");
        try(var c=DriverManager.getConnection(MYSQL.getJdbcUrl(),"sigoc_app",app);var s=c.createStatement()) {
            s.executeUpdate("INSERT INTO auditoria_evento(fecha_hora,accion,resultado) VALUES(NOW(),'GATE2','EXITO')");
            try(var rs=s.executeQuery("SELECT COUNT(*) FROM auditoria_evento WHERE accion='GATE2'")) { rs.next();assertEquals(1,rs.getInt(1)); }
            for(String sql:new String[]{"UPDATE auditoria_evento SET resultado='ALTERADO'","DELETE FROM auditoria_evento","ALTER TABLE auditoria_evento ADD COLUMN intruso INT"}) {
                SQLException ex=assertThrows(SQLException.class,()->s.executeUpdate(sql));assertEquals(1142,ex.getErrorCode());
                System.out.println("[GATE-2 privilegios] operacion prohibida rechazada por MySQL="+ex.getErrorCode());
            }
        }
        try(var context=new org.springframework.boot.builder.SpringApplicationBuilder(com.sigoc.sigoc_web.SigocWebApplication.class)
            .web(org.springframework.boot.WebApplicationType.NONE).run("--spring.flyway.url="+MYSQL.getJdbcUrl(),"--spring.datasource.url="+MYSQL.getJdbcUrl(),"--spring.datasource.username=sigoc_app","--spring.datasource.password="+app,
                "--spring.flyway.user=sigoc_migrator","--spring.flyway.password="+migrator,"--spring.jpa.hibernate.ddl-auto=validate")) {
            context.getBean(com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort.class).registrar(com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento.crear(clock,null,"GATE2_APP","test","1","EXITO","Append-only"));
        }
    }

    @Test void preflightRechazaLegacySuciaAntesDeAlterarTablas() throws Exception {
        var create=MYSQL.execInContainer("env","MYSQL_PWD="+MYSQL.getPassword(),"mysql","--user=root","--execute=CREATE DATABASE sigoc_upgrade_sucia");
        assertEquals(0,create.getExitCode(),create.getStderr());
        String url=MYSQL.getJdbcUrl().replace("/sigoc_integridad","/sigoc_upgrade_sucia");
        var ds=new org.springframework.jdbc.datasource.DriverManagerDataSource(url,"root",MYSQL.getPassword());
        org.flywaydb.core.Flyway.configure().dataSource(ds).target("2").load().migrate();
        var legacy=new JdbcTemplate(ds);
        legacy.update("INSERT INTO obra(id_obra,nombre,cliente,presupuesto_total,fecha_inicio_plan,fecha_fin_plan) VALUES(1,'Legacy','Manual',100,CURRENT_DATE,CURRENT_DATE)");
        legacy.update("INSERT INTO empleado(id_empleado,nombres_apellidos,dni,cargo,jornal_diario,fecha_ingreso) VALUES(1,'Legacy','11111111','TEST',10,CURRENT_DATE)");
        legacy.update("INSERT INTO asistencia(id_empleado,id_obra,fecha,estado) VALUES(1,1,CURRENT_DATE,'FALTA'),(1,1,CURRENT_DATE,'FALTA')");
        String antes=legacy.query("SHOW CREATE TABLE asistencia",(rs,n)->rs.getString(2)).getFirst();
        assertThrows(org.flywaydb.core.api.FlywayException.class,()->org.flywaydb.core.Flyway.configure().dataSource(ds).load().migrate());
        assertEquals(antes,legacy.query("SHOW CREATE TABLE asistencia",(rs,n)->rs.getString(2)).getFirst());
        assertEquals(2,legacy.queryForObject("SELECT COUNT(*) FROM asistencia",Integer.class));
        assertEquals(1,legacy.queryForObject("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='pago' AND COLUMN_NAME='id_ingreso_generado'",Integer.class));
        System.out.println("[GATE-2 preflight] Legacy duplicada rechazada; datos y DDL de negocio intactos");
    }
}
