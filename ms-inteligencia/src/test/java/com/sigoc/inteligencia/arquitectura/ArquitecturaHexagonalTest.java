package com.sigoc.inteligencia.arquitectura;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

/** Reglas que fallan la compilación de pruebas si alguien rompe la arquitectura hexagonal. */
class ArquitecturaHexagonalTest {

    private static final String BASE = "com.sigoc.inteligencia";
    private static final JavaClasses CLASES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASE);

    @Test
    void lasCapasSoloDependenHaciaAdentro() {
        layeredArchitecture().consideringOnlyDependenciesInLayers()
                .layer("Dominio").definedBy(BASE + ".domain..")
                .layer("Aplicacion").definedBy(BASE + ".application..")
                .layer("Infraestructura").definedBy(BASE + ".infrastructure..")
                .whereLayer("Infraestructura").mayNotBeAccessedByAnyLayer()
                .whereLayer("Aplicacion").mayOnlyBeAccessedByLayers("Infraestructura")
                .whereLayer("Dominio").mayOnlyBeAccessedByLayers("Aplicacion", "Infraestructura")
                .check(CLASES);
    }

    @Test
    void dominioYAplicacionNoConocenSpringNiJackson() {
        noClasses().that().resideInAnyPackage(BASE + ".domain..", BASE + ".application..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..", "tools.jackson..", "com.fasterxml..", "jakarta..")
                .check(CLASES);
    }

    @Test
    void soloElAdaptadorDeGeminiConoceAGemini() {
        noClasses().that().resideOutsideOfPackages(BASE + ".infrastructure.gemini..", BASE + ".infrastructure.config..")
                .should().dependOnClassesThat().resideInAPackage(BASE + ".infrastructure.gemini..")
                .check(CLASES);
    }

    @Test
    void laWebUsaElCasoDeUsoYNoElAdaptador() {
        noClasses().that().resideInAPackage(BASE + ".infrastructure.web..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        BASE + ".application.service..", BASE + ".application.port.out..")
                .check(CLASES);
    }

    @Test
    void soloElAdaptadorDeQrConoceZxing() {
        noClasses().that().resideOutsideOfPackage(BASE + ".infrastructure.qr..")
                .should().dependOnClassesThat().resideInAPackage("com.google.zxing..")
                .check(CLASES);
    }
}
