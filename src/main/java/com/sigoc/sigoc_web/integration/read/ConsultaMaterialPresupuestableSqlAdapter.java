package com.sigoc.sigoc_web.integration.read;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaMaterialPresupuestable;
import com.sigoc.sigoc_web.modules.abastecimiento.api.ConsultaMaterialActivoApi;
import org.springframework.stereotype.Repository;
/** Traduce la guarda de Obras a la lectura publica del propietario de Material. */
@Repository
public class ConsultaMaterialPresupuestableSqlAdapter implements ConsultaMaterialPresupuestable {
 private final ConsultaMaterialActivoApi materiales;
 public ConsultaMaterialPresupuestableSqlAdapter(ConsultaMaterialActivoApi materiales){this.materiales=materiales;}
 public boolean existeMaterialActivo(Integer idMaterial){return materiales.existeMaterialActivo(idMaterial);}
}
