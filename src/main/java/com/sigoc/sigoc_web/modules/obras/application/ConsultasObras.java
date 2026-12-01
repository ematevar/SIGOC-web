package com.sigoc.sigoc_web.modules.obras.application;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AvancePartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.BloqueoObraPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.modules.obras.api.*;
import com.sigoc.sigoc_web.domain.ports.out.*;
import com.sigoc.sigoc_web.modules.obras.domain.services.CalculoAvance;
import java.util.*;
/** Traduce lecturas del propietario sin abrir una transaccion adicional. */
public final class ConsultasObras implements BloqueoObrasApi,ConsultaPartidasApi,ConsultaAvancesApi {
 private final BloqueoObraPort obras;private final PartidaPort partidas;private final AvancePartidaPort avances;
 public ConsultasObras(BloqueoObraPort obras,PartidaPort partidas,AvancePartidaPort avances){this.obras=obras;this.partidas=partidas;this.avances=avances;}
 public Optional<ObraVista> findById(Integer id){return obras.findById(id).map(x->new ObraVista(x.getIdObra(),x.getIdCliente(),x.getNombre(),x.getCliente(),x.getPresupuestoTotal(),x.getFechaInicioPlan(),x.getFechaFinPlan(),x.getEstado(),x.isActivo(),x.isOperable()));}
 public Optional<ObraVista> findByIdParaActualizar(Integer id){return obras.findByIdParaActualizar(id).map(x->new ObraVista(x.getIdObra(),x.getIdCliente(),x.getNombre(),x.getCliente(),x.getPresupuestoTotal(),x.getFechaInicioPlan(),x.getFechaFinPlan(),x.getEstado(),x.isActivo(),x.isOperable()));}
 public Optional<PartidaVista> findPartida(Integer id){return partidas.findById(id).map(x->new PartidaVista(x.getIdPartida(),x.getIdObra(),x.getNombre(),x.getUnidadMedida(),x.getMetradoPlanificado(),x.isActivo()));}
 public List<PartidaVista> findActivasByObra(Integer id){return partidas.findActivasByObra(id).stream().map(x->new PartidaVista(x.getIdPartida(),x.getIdObra(),x.getNombre(),x.getUnidadMedida(),x.getMetradoPlanificado(),x.isActivo())).toList();}
 public java.math.BigDecimal avanceACorte(Integer id,java.time.LocalDate corte){return CalculoAvance.valorizacionACorte(partidas.findActivasByObra(id),avances.findActivosByObra(id),corte);}
}
