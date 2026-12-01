package com.sigoc.sigoc_web.architecture;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.security.MessageDigest;
import static org.junit.jupiter.api.Assertions.*;
class InventarioSqlTest {
 @Test void consultasRegistradasConservanLiteralesYNoEscriben() throws Exception {
  var props=new Properties();try(var in=getClass().getResourceAsStream("/fase3/sql-inventory.properties")){assertNotNull(in);props.load(in);}
  assertEquals(6,props.size());
  var patron=Pattern.compile("\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\])*\"");
  for(String archivo:props.stringPropertyNames()){
   String codigo=Files.readString(Path.of(archivo)).replace("\r\n","\n");var matcher=patron.matcher(codigo);var textos=new ArrayList<String>();while(matcher.find())textos.add(matcher.group());
   String literales=String.join("\n",textos);String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(literales.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
   assertEquals(props.getProperty(archivo),hash,archivo);
   assertFalse(Pattern.compile("(?i)\\b(INSERT\\s+INTO|UPDATE\\s+\\w+\\s+SET|DELETE\\s+FROM|ALTER\\s+TABLE)\\b").matcher(literales).find(),archivo);
  }
 }

 @Test void sqlFinancieroNoTieneEscritoresFueraDelPropietario() throws Exception {
  Path root=Path.of("src/main/java/com/sigoc/sigoc_web");
  var escritura=Pattern.compile("(?i)\\b(?:INSERT\\s+INTO|UPDATE|DELETE\\s+FROM)\\s+(?:ingreso|egreso)\\b");
  try(var archivos=Files.walk(root)){
   for(Path archivo:archivos.filter(p->p.toString().endsWith(".java")).toList()){
    if(archivo.startsWith(root.resolve("modules/finanzas")))continue;
    assertFalse(escritura.matcher(Files.readString(archivo)).find(),archivo.toString());
   }
  }
 }
}
