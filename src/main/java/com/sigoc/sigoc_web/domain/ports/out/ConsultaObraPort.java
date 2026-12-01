package com.sigoc.sigoc_web.domain.ports.out;
import com.sigoc.sigoc_web.domain.models.Obra;
import java.util.Optional;

public interface ConsultaObraPort { Optional<Obra> findById(Integer idObra); }
