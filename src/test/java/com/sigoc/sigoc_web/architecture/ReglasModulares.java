package com.sigoc.sigoc_web.architecture;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.*;
import java.util.List;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
/** Misma regla para produccion y fixtures adversas; sin excepciones de paquete. */
public final class ReglasModulares {
    public static final List<String> PROPIETARIOS=List.of("modules.identidad","modules.obras","modules.abastecimiento",
        "modules.personal","modules.finanzas","modules.cobranza","support.auditoria","support.clientes","support.autorizacion","read.reportes");
    private ReglasModulares() {}
    public static String propietario(String root,JavaClass tipo) {
        String paquete=tipo.getPackageName();
        return PROPIETARIOS.stream().filter(p->paquete.equals(root+"."+p) || paquete.startsWith(root+"."+p+".")).findFirst().orElse(null);
    }
    public static boolean api(String root,String propietario,JavaClass tipo) {
        return tipo.getPackageName().equals(root+"."+propietario+".api") || tipo.getPackageName().startsWith(root+"."+propietario+".api.");
    }
    public static ArchRule entreModulos(String root) {
        return classes().that().resideInAPackage(root+"..")
            .should(new ArchCondition<JavaClass>("consumir otros propietarios solo por API sin tipos internos transitivos") {
                public void check(JavaClass origen,ConditionEvents events) {
                    String desde=propietario(root,origen);if(desde==null)return;
                    for(var dependencia:origen.getDirectDependenciesFromSelf()) {
                        var destino=dependencia.getTargetClass();String hacia=propietario(root,destino);
                        boolean privado=hacia!=null && !desde.equals(hacia) && !api(root,hacia,destino);
                        boolean firmaInterna=api(root,desde,origen) && hacia!=null && !api(root,hacia,destino);
                        boolean legacy=destino.getName().startsWith(root+".domain.") &&
                            !List.of(root+".domain.models.UsuarioSesion",root+".domain.models.RolSistema").contains(destino.getName());
                        if(privado || firmaInterna || legacy)events.add(SimpleConditionEvent.violated(origen,dependencia.getDescription()));
                    }
                }
            });
    }
}
