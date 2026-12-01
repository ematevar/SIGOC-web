package com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Material;
import java.util.Optional;

public interface ConsultaMaterialPort { Optional<Material> findById(Integer idMaterial); }
