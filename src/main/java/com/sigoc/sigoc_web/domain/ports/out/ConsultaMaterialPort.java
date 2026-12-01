package com.sigoc.sigoc_web.domain.ports.out;
import com.sigoc.sigoc_web.domain.models.Material;
import java.util.Optional;

public interface ConsultaMaterialPort { Optional<Material> findById(Integer idMaterial); }
