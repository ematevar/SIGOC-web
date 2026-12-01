package com.sigoc.sigoc_web;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.transaction.annotation.Transactional;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Funciones de aptitud arquitectónica (Fitness Functions) que verifican automáticamente
 * las invariantes de la Arquitectura Hexagonal en cada compilación.
 */
@AnalyzeClasses(packages = "com.sigoc.sigoc_web", importOptions = ImportOption.DoNotIncludeTests.class)
public class ArquitecturaHexagonalFitnessTest {

    @ArchTest
    static final ArchRule dominioNoDependeDeAplicacionNiInfraestructuraNiFramework =
            noClasses().that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..application..",
                            "..infrastructure..",
                            "org.springframework..",
                            "jakarta.."
                    );

    @ArchTest
    static final ArchRule aplicacionNoDependeDeInfraestructuraNiFramework =
            noClasses().that().resideInAPackage("..application..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..infrastructure..",
                            "org.springframework..",
                            "jakarta.."
                    );

    @ArchTest
    static final ArchRule controladoresNoDependenDeCasosDeUsoConcretos =
            noClasses().that().resideInAPackage("..infrastructure.controllers..")
                    .should().dependOnClassesThat().resideInAPackage("..application.usecases..");

    @ArchTest
    static final ArchRule controladoresNoDependenDeRepositoriosNiEntidades =
            noClasses().that().resideInAPackage("..infrastructure.controllers..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..infrastructure.repositories..",
                            "..infrastructure.entities.."
                    );

    @ArchTest
    static final ArchRule controladoresNoDeclaranTransactional =
            methods().that().areDeclaredInClassesThat().resideInAPackage("..infrastructure.controllers..")
                    .should().notBeAnnotatedWith(Transactional.class);

    @ArchTest static final ArchRule propietariosSoloPorApi =
        com.sigoc.sigoc_web.architecture.ReglasModulares.entreModulos("com.sigoc.sigoc_web");
    @ArchTest static final ArchRule capasModularesSinFramework =
        com.sigoc.sigoc_web.architecture.ReglasModulares.capasSinFramework("com.sigoc.sigoc_web");
    @ArchTest static final ArchRule apiNoPublicaJpa = noClasses().that().resideInAPackage("..api..")
        .should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..","org.springframework.data..");
    @ArchTest static final ArchRule escritorFinancieroPropio = noClasses().that()
        .resideOutsideOfPackages("..modules.finanzas..","..bootstrap..")
        .should().dependOnClassesThat().resideInAnyPackage("..modules.finanzas.infrastructure..","..modules.finanzas.domain..");
    @ArchTest static void propietariosSinCiclos(com.tngtech.archunit.core.domain.JavaClasses tipos){
        com.sigoc.sigoc_web.architecture.ReglasModulares.comprobarCiclos("com.sigoc.sigoc_web",tipos);
    }
    @ArchTest static void lecturaSinLlamadasDeEscritura(com.tngtech.archunit.core.domain.JavaClasses tipos){
        for(var tipo:tipos){if(!tipo.getPackageName().startsWith("com.sigoc.sigoc_web.read.reportes") &&
            !tipo.getPackageName().startsWith("com.sigoc.sigoc_web.integration.read"))continue;
            for(var llamada:tipo.getMethodCallsFromSelf()){
                var destino=llamada.getTarget();String owner=destino.getOwner().getName();
                if((owner.startsWith("org.springframework.jdbc.") || owner.equals("jakarta.persistence.EntityManager") || owner.equals("jakarta.persistence.Query")) &&
                    java.util.Set.of("update","batchUpdate","executeUpdate","persist","merge","remove").contains(destino.getName()))
                    throw new AssertionError(llamada.getDescription());
            }
        }
    }
}
