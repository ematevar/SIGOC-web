package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Egreso;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Ingreso;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaDependenciasObra;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaDependenciasPartida;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaMaterialPresupuestable;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarPartidaUseCase;
import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.domain.ports.out.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
@Testcontainers(disabledWithoutDocker=true)
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class GuardasSqlMySqlIT {
    @Container static final MySQLContainer<?> MYSQL=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase1_guardas");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r){
        r.add("spring.datasource.url",MYSQL::getJdbcUrl);
        r.add("spring.datasource.username",MYSQL::getUsername);
        r.add("spring.datasource.password",MYSQL::getPassword);
        r.add("spring.datasource.driver-class-name",()->"com.mysql.cj.jdbc.Driver");
        r.add("spring.jpa.database-platform",()->"org.hibernate.dialect.MySQLDialect");
        r.add("spring.jpa.hibernate.ddl-auto",()->"create-drop");
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired ConsultaDependenciasObra obras;
    @BeforeEach void datos(){
        MySqlLineaBaseDatos.reiniciar(jdbc,clock);
        jdbc.update("DELETE FROM asistencia");jdbc.update("DELETE FROM partida");
    }
    private void partida(){jdbc.update("INSERT INTO partida(id_partida,id_obra,nombre,unidad_medida,metrado_planificado,peso_presupuestal,activo) VALUES(200,100,'Partida','m2',100,100,1)");}
    @ParameterizedTest @ValueSource(strings={"partida","asistencia","ingreso","egreso","cierre_planilla","valorizacion","pago"})
    void obraReconoceCadaOrigenActivoYExcluyeBajaLogica(String tabla){
        assertFalse(obras.tieneMovimientos(100));
        switch(tabla){
            case "partida" -> partida();
            case "asistencia" -> jdbc.update("INSERT INTO asistencia(id_empleado,id_obra,fecha,estado,activo) VALUES(500,100,CURRENT_DATE,'PRESENTE',1)");
            case "ingreso" -> jdbc.update("INSERT INTO ingreso(id_obra,fecha,concepto,monto,activo) VALUES(100,CURRENT_DATE,'Ingreso',10,1)");
            case "egreso" -> jdbc.update("INSERT INTO egreso(id_obra,fecha,tipo_egreso,concepto,monto,activo) VALUES(100,CURRENT_DATE,'Otros','Egreso',10,1)");
            case "cierre_planilla" -> jdbc.update("INSERT INTO cierre_planilla(id_obra,fecha_inicio_periodo,fecha_fin_periodo,fecha_cierre,monto_total,id_usuario,activo) VALUES(100,CURRENT_DATE,CURRENT_DATE,CURRENT_TIMESTAMP,10,1,1)");
            case "valorizacion" -> MySqlLineaBaseDatos.comprobante(jdbc,clock);
            case "pago" -> jdbc.update("INSERT INTO pago(id_obra,monto,metodo_pago,codigo_operacion,pasarela,moneda_cobro,fecha_pago,estado,activo) VALUES(100,10,'EFECTIVO','GUARDA','SIMULADA','PEN',CURRENT_TIMESTAMP,'APROBADO',1)");
            default -> throw new AssertionError(tabla);
        }
        assertTrue(obras.tieneMovimientos(100));assertFalse(obras.tieneMovimientos(999));
        jdbc.update("UPDATE "+tabla+" SET activo=0");
        assertFalse(obras.tieneMovimientos(100));
        jdbc.update("UPDATE "+tabla+" SET activo=1");assertTrue(obras.tieneMovimientos(100));
    }
    @Autowired ConsultaDependenciasPartida partidas;
    @ParameterizedTest @ValueSource(strings={"avance_partida","consumo_material","produccion_empleado"})
    void partidaReconoceCadaOrigenYExcluyeInactivos(String tabla){
        partida();assertFalse(partidas.tieneMovimientos(200));
        switch(tabla){
            case "avance_partida" -> jdbc.update("INSERT INTO avance_partida(id_partida,fecha_reporte,porcentaje_avance,id_usuario,activo) VALUES(200,CURRENT_DATE,10,1,1)");
            case "consumo_material" -> jdbc.update("INSERT INTO consumo_material(id_partida,id_material,fecha_consumo,cantidad,id_usuario,activo) VALUES(200,300,CURRENT_DATE,10,1,1)");
            case "produccion_empleado" -> jdbc.update("INSERT INTO produccion_empleado(id_empleado,id_partida,fecha,cantidad_producida,activo) VALUES(500,200,CURRENT_DATE,10,1)");
            default -> throw new AssertionError(tabla);
        }
        assertTrue(partidas.tieneMovimientos(200));assertFalse(partidas.tieneMovimientos(999));
        jdbc.update("UPDATE "+tabla+" SET activo=0");assertFalse(partidas.tieneMovimientos(200));
        jdbc.update("UPDATE "+tabla+" SET activo=1");assertTrue(partidas.tieneMovimientos(200));
    }
    @Autowired ConsultaMaterialPresupuestable materiales;
    @Autowired com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarPartidaUseCase gestionarPartida;
    @Test void materialActivoInactivoYAusente(){
        assertTrue(materiales.existeMaterialActivo(300));assertFalse(materiales.existeMaterialActivo(999));
        jdbc.update("UPDATE material SET activo=0 WHERE id_material=300");
        assertFalse(materiales.existeMaterialActivo(300));
    }
    @Test void asignacionYReactivacionConservanIdentidadYRechazanMaterialInactivo(){
        partida();
        var actor=new com.sigoc.sigoc_web.domain.models.UsuarioSesion(2,"res","Residente",com.sigoc.sigoc_web.domain.models.RolSistema.RESIDENTE,false);
        var primera=gestionarPartida.asignarMaterial(actor,200,300,java.math.BigDecimal.TEN);
        gestionarPartida.eliminarMaterial(actor,primera.getIdPartidaMaterial());
        var segunda=gestionarPartida.asignarMaterial(actor,200,300,new java.math.BigDecimal("20"));
        assertEquals(primera.getIdPartidaMaterial(),segunda.getIdPartidaMaterial());
        assertEquals(0,new java.math.BigDecimal("20.00").compareTo(segunda.getCantidadPresupuestada()));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM partida_material",Integer.class));
        jdbc.update("UPDATE material SET activo=0 WHERE id_material=300");
        assertThrows(com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException.class,()->gestionarPartida.asignarMaterial(actor,200,300,java.math.BigDecimal.TEN));
    }
}
