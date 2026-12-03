package com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Material;
import java.util.Optional;
import java.math.BigDecimal;

public interface StockMaterialPort {
    /** Requiere TX de escritura; retiene exclusion de la fila hasta commit/rollback. */
    Optional<Material> findByIdParaActualizar(Integer idMaterial);
    void actualizarStock(Integer idMaterial, BigDecimal nuevoStock, BigDecimal nuevoCostoRef);
}
