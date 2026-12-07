package com.sigoc.sigoc_web.integration.read;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaDependenciasPartida;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
/** Solo lectura sobre el esquema compartido; no modifica tablas ni agrega locks. */
@Repository
public class ConsultaDependenciasPartidaSqlAdapter implements ConsultaDependenciasPartida {
    private final EntityManager em;
    public ConsultaDependenciasPartidaSqlAdapter(EntityManager em){this.em=em;}
    private static final String SQL_TIENE_MOVIMIENTOS = """
            SELECT 1 FROM (
                SELECT id_partida FROM avance_partida WHERE activo = 1
                UNION ALL SELECT id_partida FROM consumo_material WHERE activo = 1
                UNION ALL SELECT id_partida FROM produccion_empleado WHERE activo = 1
                UNION ALL SELECT id_partida FROM egreso WHERE activo = 1 AND id_partida IS NOT NULL
            ) t WHERE t.id_partida = :idPartida
            """;

    @Override
    @Transactional(readOnly = true)
    public boolean tieneMovimientos(Integer idPartida) {
        return !em.createNativeQuery(SQL_TIENE_MOVIMIENTOS)
                .setParameter("idPartida", idPartida)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

}
