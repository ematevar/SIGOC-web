package com.sigoc.sigoc_web.architecture;

import com.sigoc.sigoc_web.support.auditoria.infrastructure.repositories.AuditoriaEventoJpaRepository;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class PersistenciaModularFitnessTest {
    @Test void reportesNoDecidenElModeloConsultandoMetadatosDelServidor() throws Exception {
        String source=Files.readString(Path.of("src/main/java/com/sigoc/sigoc_web/read/reportes/infrastructure/adapters/ReporteJdbcAdapter.java"));
        assertFalse(source.toLowerCase(java.util.Locale.ROOT).contains("information_schema"));
        assertFalse(source.contains("getMetaData()"));
    }
    @Test void bitacoraNoExponeUnaApiDeBorradoOActualizacion() {
        assertTrue(Arrays.stream(AuditoriaEventoJpaRepository.class.getMethods())
            .allMatch(m->m.getName().equals("save") || m.getName().startsWith("find")),
            "El repositorio publico de bitacora solo admite append y lecturas");
    }
}
