package com.sigoc.sigoc_web.infrastructure;

import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.in.GestionarUsuarioUseCase;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class AdministracionUsuariosMySqlIT {
 @Container static final MySQLContainer<?> MYSQL=new MySQLContainer<>("mysql:8.0.36").withDatabaseName("admin_concurrente");
 @DynamicPropertySource static void base(DynamicPropertyRegistry registry){MySqlPropiedadesPrueba.registrar(registry,MYSQL);}
 @Autowired JdbcTemplate jdbc;
 @Autowired GestionarUsuarioUseCase usuarios;
 @BeforeEach void datos(){
  jdbc.update("DELETE FROM usuario");jdbc.update("DELETE FROM rol");
  jdbc.update("INSERT INTO rol(id_rol,nombre_rol,activo) VALUES(1,'ADMIN',1),(2,'GERENTE',1)");
  for(int id=1;id<=2;id++)jdbc.update("INSERT INTO usuario(id_usuario,nombre_completo,usuario_login,contrasena_hash,id_rol,estado,activo) VALUES(?,?,?,?,1,1,1)",id,"Admin "+id,"admin"+id,"hash-sintetico");
 }
 @Test void dosBajasSimultaneasConservanUnAdministrador() throws Exception { comprobar(false); }
 @Test void bajaYCambioDeRolSimultaneosConservanUnAdministrador() throws Exception { comprobar(true); }
 private void comprobar(boolean cambiarRol) throws Exception {
  var listos=new CountDownLatch(2);var inicio=new CountDownLatch(1);
  try(var executor=Executors.newFixedThreadPool(2)){
   var primero=executor.submit(()->operar(1,false,listos,inicio));
   var segundo=executor.submit(()->operar(2,cambiarRol,listos,inicio));
   assertTrue(listos.await(5,TimeUnit.SECONDS));inicio.countDown();
   int exitos=(primero.get(20,TimeUnit.SECONDS)?1:0)+(segundo.get(20,TimeUnit.SECONDS)?1:0);
   assertEquals(1,exitos);
  }
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE u.activo=1 AND r.nombre_rol='ADMIN'",Integer.class));
 }
 private boolean operar(int id,boolean cambiarRol,CountDownLatch listos,CountDownLatch inicio) throws InterruptedException {
  listos.countDown();assertTrue(inicio.await(5,TimeUnit.SECONDS));
  var actor=new UsuarioSesion(id,"admin"+id,"Admin "+id,RolSistema.ADMIN,false);
  try{
   if(cambiarRol)usuarios.actualizar(actor,id,"Admin "+id,2);else usuarios.cambiarEstado(actor,id,false);
   return true;
  }catch(ReglaNegocioException ex){assertTrue(ex.getMessage().contains("Administrador activo"),ex.getMessage());return false;}
 }
}
