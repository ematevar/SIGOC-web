package com.sigoc.sigoc_web.modules.obras.domain.ports.out;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import java.util.Optional;

public interface ConsultaObraPort { Optional<Obra> findById(Integer idObra); }
