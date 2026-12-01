package com.sigoc.sigoc_web.modules.obras.domain.ports.out;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import java.util.Optional;
import java.util.List;

public interface AdministracionObraPort extends BloqueoObraPort {
    List<Obra> findAllActivas();
    Obra guardar(Obra obra);
    void desactivar(Integer idObra);
    void cerrar(Integer idObra);
}
