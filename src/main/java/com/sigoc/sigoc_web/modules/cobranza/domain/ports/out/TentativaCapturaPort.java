package com.sigoc.sigoc_web.modules.cobranza.domain.ports.out;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura;
import java.util.List;
import java.util.Optional;
public interface TentativaCapturaPort {
    boolean disponible();
    void verificarEsquema();
    Optional<TentativaCaptura> findById(String id);
    /** Requiere la TX del llamador y el lock previo de Comprobante. */
    Optional<TentativaCaptura> findByIdParaActualizar(String id);
    Optional<TentativaCaptura> findByOrden(String proveedor,String orden);
    Optional<TentativaCaptura> findAbiertaByComprobante(Integer idComprobante);
    List<TentativaCaptura> pendientes();
    void insertar(TentativaCaptura tentativa);
    /** CAS obligatorio; no cambia el snapshot ni la identidad. */
    void actualizar(TentativaCaptura tentativa,long versionAnterior);
}
