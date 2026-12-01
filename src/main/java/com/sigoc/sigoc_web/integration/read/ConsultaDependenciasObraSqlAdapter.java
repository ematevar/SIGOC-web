package com.sigoc.sigoc_web.integration.read;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaDependenciasObra;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
/** Solo lectura sobre el esquema compartido; no modifica tablas ni agrega locks. */
@Repository
public class ConsultaDependenciasObraSqlAdapter implements ConsultaDependenciasObra {
    private final EntityManager em;
    public ConsultaDependenciasObraSqlAdapter(EntityManager em){this.em=em;}
    private static final String SQL_TIENE_MOVIMIENTOS = """
            SELECT 1 FROM (
                SELECT id_obra FROM partida WHERE activo = 1
                UNION ALL SELECT id_obra FROM asistencia WHERE activo = 1
                UNION ALL SELECT id_obra FROM ingreso WHERE activo = 1
                UNION ALL SELECT id_obra FROM egreso WHERE activo = 1
                UNION ALL SELECT id_obra FROM cierre_planilla WHERE activo = 1
                UNION ALL SELECT id_obra FROM valorizacion WHERE activo = 1
                UNION ALL SELECT id_obra FROM pago WHERE activo = 1
            ) t WHERE t.id_obra = :idObra
            """;

    @Override
    @Transactional(readOnly = true)
    public boolean tieneMovimientos(Integer idObra) {
        return !em.createNativeQuery(SQL_TIENE_MOVIMIENTOS)
                .setParameter("idObra", idObra)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

}
