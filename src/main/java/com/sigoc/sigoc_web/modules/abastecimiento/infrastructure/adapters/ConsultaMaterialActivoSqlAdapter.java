package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.adapters;
import com.sigoc.sigoc_web.modules.abastecimiento.api.ConsultaMaterialActivoApi;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
/** Solo lectura sobre el esquema compartido; no modifica tablas ni agrega locks. */
@Repository
public class ConsultaMaterialActivoSqlAdapter implements ConsultaMaterialActivoApi {
    private final EntityManager em;
    public ConsultaMaterialActivoSqlAdapter(EntityManager em){this.em=em;}
    @Override
    @Transactional(readOnly = true)
    public boolean existeMaterialActivo(Integer idMaterial) {
        return !em.createNativeQuery(
                        "SELECT 1 FROM material WHERE id_material = :idMaterial AND activo = 1")
                .setParameter("idMaterial", idMaterial)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

}
