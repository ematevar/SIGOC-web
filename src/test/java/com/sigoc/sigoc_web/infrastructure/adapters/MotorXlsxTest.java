package com.sigoc.sigoc_web.infrastructure.adapters;
import com.sigoc.sigoc_web.read.reportes.api.FormatoExportacion;
import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.ExportadorReporteAdapter;
import com.sigoc.sigoc_web.read.reportes.infrastructure.adapters.reportes.MotorXlsx;
import com.sigoc.sigoc_web.domain.models.*;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.util.*;
import java.util.zip.*;
import static org.junit.jupiter.api.Assertions.*;
class MotorXlsxTest {
    private final MotorXlsx motor=new MotorXlsx();
    private Map<String,String> entradas(byte[] bytes) throws Exception {
        var result=new TreeMap<String,String>();
        try(var zip=new ZipInputStream(new ByteArrayInputStream(bytes),StandardCharsets.UTF_8)){
            for(var e=zip.getNextEntry();e!=null;e=zip.getNextEntry())result.put(e.getName(),new String(zip.readAllBytes(),StandardCharsets.UTF_8));
        }
        var factory=javax.xml.parsers.DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        for(String xml:result.values())factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        return result;
    }
    @Test void estructuraColumnasMasAllaDeZTiposEscapeYFilaLarga() throws Exception {
        var cols=new ArrayList<String>();var fila=new ArrayList<Object>();
        for(int i=0;i<28;i++){cols.add("Columna "+i);fila.add("Texto "+i);}
        fila.set(0,new BigDecimal("123.40"));fila.set(1,"<José & \"Ana\"> ' Ñ 第二 😀");fila.set(2,null);
        String largo="Contenido extenso ".repeat(100);fila.set(27,largo);
        var reporte=new Reporte("Título & más",cols,List.of(fila));
        var entries=entradas(motor.exportar(reporte));var sheet=entries.get("xl/worksheets/sheet1.xml");
        assertEquals(5,entries.size());assertTrue(sheet.contains("r=\"AB3\""));assertTrue(sheet.contains(largo));
        assertTrue(sheet.contains("<c r=\"A3\" t=\"n\"><v>123.40</v></c>"));
        assertTrue(sheet.contains("&lt;José &amp; &quot;Ana&quot;&gt; &apos; Ñ 第二 😀"));
        assertTrue(sheet.contains("width=\"54\""));assertTrue(sheet.contains("<c r=\"C3\" t=\"inlineStr\"><is><t></t></is></c>"));
        assertEquals(entradas(new ExportadorReporteAdapter().exportar(reporte,FormatoExportacion.XLSX)),entries);
    }
    @Test void reporteVacioMantieneTituloYCabeceraSinFilasInventadas() throws Exception {
        var reporte=new Reporte("Vacío",List.of("Concepto"),List.of());
        String sheet=entradas(motor.exportar(reporte)).get("xl/worksheets/sheet1.xml");
        assertTrue(sheet.contains("Vacío"));assertTrue(sheet.contains("Concepto"));assertFalse(sheet.contains("<row r=\"3\">"));
        assertEquals(5,entradas(motor.exportar(new Reporte("T",List.of(),List.of()))).size());
    }
}
