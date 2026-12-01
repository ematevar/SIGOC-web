package com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Material;
import java.util.Optional;
import java.util.List;

public interface CatalogoMaterialPort extends ConsultaMaterialPort {
    List<Material> findAllActivos();
    List<Material> findAlertasStockMinimo();
    Material guardar(Material material);
    void desactivar(Integer idMaterial);
}
