package com.sigoc.sigoc_web.modules.obras.application;
import com.sigoc.sigoc_web.modules.obras.api.ConsultaAvanceValorizableApi;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AvancePartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.services.CalculoAvance;
import java.math.BigDecimal;
import java.time.LocalDate;
/** Conserva la TX y el numero de lecturas de la linea base; no duplica la formula. */
public final class ConsultaAvanceValorizable implements ConsultaAvanceValorizableApi {
 private final PartidaPort partidas;private final AvancePartidaPort avances;
 public ConsultaAvanceValorizable(PartidaPort partidas,AvancePartidaPort avances){this.partidas=partidas;this.avances=avances;}
 public Resumen resumenACorte(Integer idObra,LocalDate corte){
  var activas=partidas.findActivasByObra(idObra);
  if(activas.isEmpty())return new Resumen(0,BigDecimal.ZERO);
  return new Resumen(activas.size(),CalculoAvance.valorizacionACorte(activas,avances.findActivosByObra(idObra),corte));
 }
}
