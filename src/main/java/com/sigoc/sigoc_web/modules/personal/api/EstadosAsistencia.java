package com.sigoc.sigoc_web.modules.personal.api;
import java.util.List;
/** Definicion semantica de Personal compartida con los parametros de lectura SQL.
 * Java conserva trim/toUpperCase existentes; SQL conserva UPPER sin agregar TRIM.
 */
public final class EstadosAsistencia {
    private static final List<String> VALIDOS = List.of("PRESENTE", "TARDANZA", "ASISTIO", "ASISTIÓ");
    private EstadosAsistencia() {}
    public static List<String> validos() { return VALIDOS; }
    public static boolean esValida(String estado) {
        return estado != null && VALIDOS.contains(estado.trim().toUpperCase());
    }
}
