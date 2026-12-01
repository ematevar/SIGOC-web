package com.sigoc.sigoc_web.infrastructure.adapters;
import com.sigoc.sigoc_web.read.reportes.api.FormatoExportacion;
import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.ExportadorReporteAdapter;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.reportes.MotorCsv;
import com.sigoc.sigoc_web.domain.models.*;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.util.*;
import java.util.zip.*;
import static org.junit.jupiter.api.Assertions.*;
class MotorCsvTest {
    private final MotorCsv motor=new MotorCsv();
    @Test void formulasTextualesNoSeConfundenConNumerosLegitimos(){
        var reporte=new Reporte("T",List.of("=Cabecera","Dato"),List.of(
                List.of("=1+1",new BigDecimal("-1.20")),List.of("  +SUM(A1:A2)","@SUM(A1)"),List.of("-texto","\t=1+1")));
        var texto=new String(motor.exportar(reporte),StandardCharsets.UTF_8);
        assertTrue(texto.contains("\"'=Cabecera\""));assertTrue(texto.contains("\"'=1+1\",\"-1.20\""));
        assertTrue(texto.contains("\"'  +SUM(A1:A2)\""));assertTrue(texto.contains("\"'@SUM(A1)\""));
        assertTrue(texto.contains("\"'-texto\",\"'\t=1+1\""));
    }
    @Test void unicodeComillasSaltosYNulosConservanContenidoExacto(){
        var reporte=new Reporte("Titulo",List.of("Descripción","Valor"),
                List.of(Arrays.asList("Ñandú, \"José\"\n第二行 😀",null),List.of("Más",new BigDecimal("1.20"))));
        var texto=new String(motor.exportar(reporte),StandardCharsets.UTF_8);
        assertEquals("\uFEFF\"Descripción\",\"Valor\"\n\"Ñandú, \"\"José\"\"\n第二行 😀\",\"\"\n\"Más\",\"1.20\"\n",texto);
        assertArrayEquals(new ExportadorReporteAdapter().exportar(reporte,FormatoExportacion.CSV),motor.exportar(reporte));
    }
    @Test void sinFilasYCompletamenteVacioMantienenCabecerasYBom(){
        assertEquals("\uFEFF\"A\"\n",new String(motor.exportar(new Reporte("T",List.of("A"),List.of())),StandardCharsets.UTF_8));
        assertEquals("\uFEFF\n",new String(motor.exportar(new Reporte("T",List.of(),List.of())),StandardCharsets.UTF_8));
    }
}
