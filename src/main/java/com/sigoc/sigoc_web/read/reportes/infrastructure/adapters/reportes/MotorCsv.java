package com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.reportes;

import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

/** Motor interno de CSV; conserva el formato y sus reglas anteriores. */
public final class MotorCsv {
    public byte[] exportar(Reporte reporte) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append(reporte.columnas().stream().map(this::csv).collect(Collectors.joining(","))).append("\n");
        for (List<Object> row : reporte.filas()) {
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(csv(row.get(i)));
            }
            sb.append("\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String csv(Object valor) {
        String s=valor==null?"":valor.toString();
        if(valor instanceof CharSequence && esFormula(s))s="'"+s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
    private boolean esFormula(String texto) {
        if(texto.isEmpty())return false;
        String limpio=texto.stripLeading();
        return "\t\r\n".indexOf(texto.charAt(0))>=0
                || (!limpio.isEmpty() && "=+-@".indexOf(limpio.charAt(0))>=0);
    }
}
