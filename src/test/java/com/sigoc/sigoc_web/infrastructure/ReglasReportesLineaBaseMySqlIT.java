package com.sigoc.sigoc_web.infrastructure;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.GestionarValorizacionUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarPlanillaUseCase;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarAvanceUseCase;

import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.domain.ports.in.*;
import com.sigoc.sigoc_web.domain.ports.out.ReporteQueryPort;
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

import java.math.BigDecimal;
import java.time.*;

import static org.junit.jupiter.api.Assertions.*;

/** P4/P5: comparacion con SQL MySQL real, no SQL emulado por H2. */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReglasReportesLineaBaseMySqlIT {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36").withDatabaseName("fase0_reglas");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", MYSQL::getJdbcUrl);
        r.add("spring.datasource.username", MYSQL::getUsername);
        r.add("spring.datasource.password", MYSQL::getPassword);
        r.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        r.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.MySQLDialect");
        r.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired GestionarAvanceUseCase avances;
    @Autowired GestionarValorizacionUseCase valorizaciones;
    @Autowired GestionarPlanillaUseCase planillas;
    @Autowired ReporteQueryPort reportes;
    private static final UsuarioSesion ACTOR = new UsuarioSesion(4,"cont","Contador",RolSistema.CONTADOR,false);

    @BeforeEach void datos() { MySqlLineaBaseDatos.reiniciar(jdbc,clock); }

    @Test void curvaSqlYValorizacionACorteCoincidenSinConfundirElAvanceActual() {
        LocalDate hoy = LocalDate.now(clock).minusDays(2);
        LocalDate corte = hoy.minusDays(10);
        jdbc.update("UPDATE partida SET peso_presupuestal=33.33 WHERE id_partida=200");
        jdbc.update("INSERT INTO partida(id_partida,id_obra,nombre,unidad_medida,metrado_planificado,peso_presupuestal,activo) VALUES(201,100,'Segunda','m2',100,66.67,1)");
        avance(11,200,corte,"50.00",true);
        avance(12,200,corte,"66.66",true);
        avance(13,200,hoy,"90.00",true);
        avance(14,201,corte.minusDays(1),"12.34",true);
        avance(15,201,corte,"99.00",false);

        assertEquals(new BigDecimal("38.22"),avances.obtenerAvanceObra(ACTOR,100));
        var calculo = valorizaciones.previsualizar(ACTOR,100,corte.minusDays(1),corte);
        assertEquals(new BigDecimal("30.44"),calculo.avanceAcumulado());
        assertEquals(new BigDecimal("304.40"),calculo.subtotal());
        assertEquals(new BigDecimal("54.79"),calculo.igv());
        assertEquals(new BigDecimal("359.19"),calculo.total());
        var filas = reportes.consultarCurvaS(100,corte,corte).filas();
        assertEquals(1,filas.size());
        assertEquals(corte.toString(),filas.getFirst().get(1));
        assertEquals(0,new BigDecimal("30.44").compareTo(new BigDecimal(filas.getFirst().get(3).toString())));
        assertTrue(reportes.consultarCurvaS(999,corte,corte).filas().isEmpty());
    }

    @Test void productividadSqlYPlanillaCuentanLosMismosEstadosHeredados() {
        jdbc.update("DELETE FROM asistencia");
        jdbc.update("UPDATE empleado SET activo=0 WHERE id_empleado=501");
        LocalDate hasta = LocalDate.now(clock).minusDays(2);
        String[] estados = {"PRESENTE","TARDANZA","ASISTIO","ASISTIÓ","FALTA","PERMISO","OTRO"};
        for (int i=0;i<estados.length;i++) {
            jdbc.update("INSERT INTO asistencia(id_empleado,id_obra,fecha,estado,activo) VALUES(500,100,?,?,1)",hasta.minusDays(i),estados[i]);
        }
        var filas = reportes.consultarPersonalProductividad(100,hasta.minusDays(6),hasta).filas();
        assertEquals(1,filas.size());
        assertEquals(4,((Number)filas.getFirst().get(3)).intValue());
        assertEquals(57.14,((Number)filas.getFirst().get(4)).doubleValue());
        assertEquals(new BigDecimal("400.00"),planillas.previsualizar(ACTOR,100,hasta.minusDays(6),hasta).totalPlanilla());
    }

    @Test void redondeoSqlConservaPropositoDeCurvaSinIgualarValorizacion() {
        LocalDate corte=LocalDate.now(clock).minusDays(2);
        jdbc.update("UPDATE partida SET peso_presupuestal=0.01 WHERE id_partida=200");
        jdbc.update("INSERT INTO partida(id_partida,id_obra,nombre,unidad_medida,metrado_planificado,peso_presupuestal,activo) VALUES(201,100,'Segunda','m2',100,0.01,1),(202,100,'Resto','m2',100,99.98,1)");
        avance(11,200,corte,"24.50",true);avance(12,201,corte,"24.50",true);
        assertEquals(new BigDecimal("0.00"),avances.obtenerAvanceObra(ACTOR,100));
        assertEquals(new BigDecimal("0.01"),valorizaciones.previsualizar(ACTOR,100,corte,corte).avanceAcumulado());
        var filas=reportes.consultarCurvaS(100,corte,corte).filas();
        assertEquals(1,filas.size());
        assertEquals(0.0,((Number)filas.getFirst().get(3)).doubleValue());
    }

    private void avance(int id,int partida,LocalDate fecha,String porcentaje,boolean activo) {
        jdbc.update("INSERT INTO avance_partida(id_avance,id_partida,fecha_reporte,porcentaje_avance,activo,id_usuario) VALUES(?,?,?,?,?,4)",
                id,partida,fecha,new BigDecimal(porcentaje),activo);
    }
}
