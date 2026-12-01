package com.sigoc.sigoc_web.architecture;
import org.junit.jupiter.api.Test;
import com.tngtech.archunit.core.importer.*;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class CoberturaModularTest {
 @Test void todosLosPropietariosYApisTienenClases() throws Exception {
  var tipos=new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests()).importPackages("com.sigoc.sigoc_web");
  var lineas=new ArrayList<String>();
  for(String owner:ReglasModulares.PROPIETARIOS){
   var propios=tipos.stream().filter(t->owner.equals(ReglasModulares.propietario("com.sigoc.sigoc_web",t))).toList();
   long api=propios.stream().filter(t->ReglasModulares.api("com.sigoc.sigoc_web",owner,t)).count();
   assertFalse(propios.isEmpty(),owner);assertTrue(api>0,owner);lineas.add(owner+"="+propios.size()+",api="+api);
  }
  Files.write(Path.of("target/fase3-propietarios.txt"),lineas);
 }
 @Test void soloPermanecenDosTiposCompatiblesEnElDominioAnterior() throws Exception {
  try(var files=Files.walk(Path.of("src/main/java/com/sigoc/sigoc_web/domain"))){
   assertEquals(Set.of("models/UsuarioSesion.java","models/RolSistema.java"),files.filter(p->p.toString().endsWith(".java")).map(p->Path.of("src/main/java/com/sigoc/sigoc_web/domain").relativize(p).toString().replace('\\','/')).collect(java.util.stream.Collectors.toSet()));
  }
 }

 @Test void ningunaClaseProductivaQuedaFueraDePropietarioOComposicion() throws Exception {
  Path root=Path.of("src/main/java/com/sigoc/sigoc_web");
  try(var archivos=Files.walk(root)){
   for(Path p:archivos.filter(p->p.toString().endsWith(".java")).toList()){
    String nombre=root.relativize(p).toString().replace('\\','/');
    boolean conocido=nombre.equals("SigocWebApplication.java") || nombre.equals("domain/models/UsuarioSesion.java") || nombre.equals("domain/models/RolSistema.java") || nombre.startsWith("bootstrap/") || nombre.startsWith("shared/kernel/") || nombre.startsWith("integration/read/") || ReglasModulares.PROPIETARIOS.stream().anyMatch(owner->nombre.startsWith(owner.replace('.','/')+"/"));
    assertTrue(conocido,nombre);
   }
  }
 }
}
