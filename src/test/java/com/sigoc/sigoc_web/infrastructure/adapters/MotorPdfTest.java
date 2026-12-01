package com.sigoc.sigoc_web.infrastructure.adapters;
import com.sigoc.sigoc_web.read.reportes.api.FormatoExportacion;
import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.ExportadorReporteAdapter;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.reportes.MotorPdf;
import com.sigoc.sigoc_web.domain.models.*;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.zip.*;
import static org.junit.jupiter.api.Assertions.*;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
class MotorPdfTest {
    private final MotorPdf motor=new MotorPdf();
    private List<String> paginas(byte[] bytes) throws Exception {
        try(var reader=new PdfReader(bytes)){
            var result=new ArrayList<String>();var extractor=new PdfTextExtractor(reader);
            // La fecha-hora de generacion (cabecera y pie) cambia por minuto; no forma parte del contrato comparado.
            for(int p=1;p<=reader.getNumberOfPages();p++)result.add(extractor.getTextFromPage(p).replaceAll("\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}","<generado>"));
            return result;
        }
    }
    @Test void vacioMantieneMensajeTituloYCabeceras() throws Exception {
        var reporte=new Reporte("Título español",List.of("Descripción","Monto"),List.of());
        String texto=String.join("\n",paginas(motor.exportar(reporte)));
        assertTrue(texto.contains("Título español"));assertTrue(texto.contains("Descripción"));
        assertTrue(texto.contains("No hay registros para los filtros seleccionados."));
        assertEquals(paginas(new ExportadorReporteAdapter().exportar(reporte,FormatoExportacion.PDF)),paginas(motor.exportar(reporte)));
    }
    @Test void filasLargasNulosEscalaYUnicodeSoportadoConservanPaginacion() throws Exception {
        var filas=new ArrayList<List<Object>>();
        for(int i=0;i<100;i++)filas.add(Arrays.asList("Inicio"+i+" José Muñoz — información áéíóú "+"contenido ".repeat(24)+"Fin"+i,
                i==0?null:new BigDecimal("123.40")));
        var reporte=new Reporte("Extenso",List.of("Descripción","Monto"),filas);
        var pages=paginas(motor.exportar(reporte));assertTrue(pages.size()>1);
        String texto=String.join("\n",pages);
        for(int i=0;i<100;i++){assertTrue(texto.contains("Inicio"+i));assertTrue(texto.contains("Fin"+i));}
        assertTrue(texto.contains("José Muñoz"));assertTrue(texto.contains("123.40"));
        assertEquals(paginas(new ExportadorReporteAdapter().exportar(reporte,FormatoExportacion.PDF)),pages);
    }
}
