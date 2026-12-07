package com.sigoc.sigoc_web.infrastructure;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.junit.jupiter.api.Assertions.*;
@Testcontainers
class MigracionBiometriaMySqlIT {
 @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36");
 @Test void actualizaDesdeV4ConservaMarcasYExigeUnaPlantillaActiva() {
  var fuente=new SingleConnectionDataSource(MYSQL.getJdbcUrl(),MYSQL.getUsername(),MYSQL.getPassword(),true);
  try {
   var jdbc=new JdbcTemplate(fuente);
   Flyway.configure().dataSource(fuente).target("4").load().migrate();
   jdbc.update("INSERT INTO empleado(id_empleado,nombres_apellidos,dni,cargo,jornal_diario,fecha_ingreso,activo) VALUES(1,'Prueba','12345678','Operario',100,'2026-01-01',1)");
   jdbc.update("INSERT INTO obra(id_obra,nombre,cliente,ubicacion,presupuesto_total,fecha_inicio_plan,fecha_fin_plan,estado,activo) VALUES(1,'Prueba','Cliente','Lima',1000,'2026-01-01','2026-12-31','En Ejecución',1)");
   jdbc.update("INSERT INTO partida(id_partida,id_obra,nombre,unidad_medida,metrado_planificado,peso_presupuestal,activo) VALUES(1,1,'Partida anterior','m2',10,100,1)");
   jdbc.update("INSERT INTO asistencia(id_empleado,id_obra,fecha,hora_entrada,hora_salida,estado,activo) VALUES(1,1,'2026-12-01','08:00:00','17:00:00','PRESENTE',1)");
   var flyway=Flyway.configure().dataSource(fuente).load();
   assertEquals(6,flyway.migrate().migrationsExecuted);
   assertNull(jdbc.queryForObject("SELECT fecha_inicio_plan FROM partida WHERE id_partida=1",java.sql.Date.class));
   assertNull(jdbc.queryForObject("SELECT fecha_fin_plan FROM partida WHERE id_partida=1",java.sql.Date.class));
   assertEquals("MANUAL",jdbc.queryForObject("SELECT metodo_entrada FROM asistencia",String.class));
   assertEquals("MANUAL",jdbc.queryForObject("SELECT metodo_salida FROM asistencia",String.class));
   String insertar="INSERT INTO plantilla_facial(id_empleado,embedding_cifrado,modelo,calidad,fecha_consentimiento,activo) VALUES(1,UNHEX(REPEAT('AA',540)),'SFACE-2021DEC',0.9,NOW(),1)";
   jdbc.update(insertar);
   assertThrows(DataIntegrityViolationException.class,()->jdbc.update(insertar));
   jdbc.update("UPDATE plantilla_facial SET activo=0,fecha_borrado=NOW(),embedding_cifrado=NULL");
   jdbc.update(insertar);
   assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM plantilla_facial WHERE activo=1",Integer.class));
   assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM plantilla_facial",Integer.class));
   assertEquals(0,flyway.migrate().migrationsExecuted);flyway.validate();
  } finally {fuente.destroy();}
 }
}
