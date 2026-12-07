package com.sigoc.sigoc_web.architecture;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.*;
import java.util.List;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
/** Misma regla para produccion y fixtures adversas; sin excepciones de paquete. */
public final class ReglasModulares {
    public static final List<String> PROPIETARIOS=List.of("modules.identidad","modules.obras","modules.abastecimiento",
        "modules.personal","modules.finanzas","modules.cobranza","support.auditoria","support.clientes","support.autorizacion","read.reportes","support.notificaciones");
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
                        if(privado || firmaInterna || legacy || destino.getName().startsWith(root+".bootstrap.") || destino.getName().startsWith(root+".integration."))events.add(SimpleConditionEvent.violated(origen,dependencia.getDescription()));
                    }
                }
            });
    }

    public static ArchRule capasSinFramework(String root) {
        return classes().that().resideInAnyPackage(root+"..domain..",root+"..application..")
            .should(new ArchCondition<JavaClass>("mantener capas sin frameworks ni infraestructura") {
                public void check(JavaClass tipo,ConditionEvents events){
                    for(var d:tipo.getDirectDependenciesFromSelf()){
                        String n=d.getTargetClass().getName();
                        if(n.startsWith("org.springframework.") || n.startsWith("jakarta.") || n.contains(".infrastructure.") ||
                           (tipo.getPackageName().contains(".domain.") && n.contains(".application.")))
                            events.add(SimpleConditionEvent.violated(tipo,d.getDescription()));
                    }
                }
            });
    }
    public static void comprobarCiclos(String root,com.tngtech.archunit.core.domain.JavaClasses tipos){
        var grafo=new java.util.TreeMap<String,java.util.Set<String>>();
        for(String p:PROPIETARIOS)grafo.put(p,new java.util.TreeSet<>());
        for(var tipo:tipos){String a=propietario(root,tipo);if(a==null)continue;
            for(var d:tipo.getDirectDependenciesFromSelf()){String z=propietario(root,d.getTargetClass());if(z!=null && !a.equals(z))grafo.get(a).add(z);}}
        var visitados=new java.util.HashSet<String>();var camino=new java.util.LinkedHashSet<String>();
        for(String nodo:grafo.keySet())visitar(nodo,grafo,visitados,camino);
    }
    private static void visitar(String nodo,java.util.Map<String,java.util.Set<String>> grafo,java.util.Set<String> visitados,java.util.Set<String> camino){
        if(camino.contains(nodo))throw new AssertionError("Ciclo entre propietarios: "+camino+" -> "+nodo);
        if(visitados.contains(nodo))return;camino.add(nodo);
        for(String siguiente:grafo.get(nodo))visitar(siguiente,grafo,visitados,camino);
        camino.remove(nodo);visitados.add(nodo);
    }
}
