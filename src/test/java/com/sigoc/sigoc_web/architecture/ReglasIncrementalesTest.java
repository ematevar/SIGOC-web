package com.sigoc.sigoc_web.architecture;
import com.tngtech.archunit.core.importer.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ReglasIncrementalesTest {
    private final String root="com.sigoc.sigoc_web.archfixtures";
    @Test void reglaDetectaModeloAjenoEnFirmaGenerica() {
        var tipos=new ClassFileImporter().importClasses(
            com.sigoc.sigoc_web.archfixtures.modules.obras.application.Prohibido.class,
            com.sigoc.sigoc_web.archfixtures.modules.finanzas.domain.IngresoInterno.class);
        assertEquals(2,tipos.size());
        var resultado=ReglasModulares.entreModulos(root).evaluate(tipos);
        assertTrue(resultado.hasViolation());
        assertTrue(resultado.getFailureReport().toString().contains("IngresoInterno"));
    }
    @Test void reglaAceptaDependenciaPorApi() {
        var tipos=new ClassFileImporter().importClasses(
            com.sigoc.sigoc_web.archfixtures.modules.obras.application.Permitido.class,
            com.sigoc.sigoc_web.archfixtures.modules.finanzas.api.Registro.class);
        assertEquals(2,tipos.size());ReglasModulares.entreModulos(root).check(tipos);
    }
    @Test void selectoresCubrenCapasLegacyYNuevasSinVacios() throws Exception {
        var tipos=new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests()).importPackages("com.sigoc.sigoc_web");
        long dominio=tipos.stream().filter(t->t.getPackageName().contains(".domain.")).count();
        long aplicacion=tipos.stream().filter(t->t.getPackageName().contains(".application.")).count();
        long web=tipos.stream().filter(t->t.getPackageName().contains(".infrastructure.controllers")).count();
        assertTrue(dominio>0);assertTrue(aplicacion>0);assertTrue(web>0);
        java.nio.file.Files.writeString(java.nio.file.Path.of("target/fase3-selectores.json"),
            "{\"domain\":"+dominio+",\"application\":"+aplicacion+",\"controllers\":"+web+"}");
    }

    @Test void capasRechazanAnotacionJpaEnDominio(){
        var tipos=new ClassFileImporter().importClasses(com.sigoc.sigoc_web.archfixtures.modules.obras.domain.FrameworkFiltrado.class);
        assertTrue(ReglasModulares.capasSinFramework(root).evaluate(tipos).hasViolation());
    }
    @Test void cicloPorApisTambienSeRechaza(){
        var tipos=new ClassFileImporter().importClasses(com.sigoc.sigoc_web.archfixtures.modules.obras.api.CicloA.class,com.sigoc.sigoc_web.archfixtures.modules.finanzas.api.CicloB.class);
        assertThrows(AssertionError.class,()->ReglasModulares.comprobarCiclos(root,tipos));
    }
}
