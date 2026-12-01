package com.sigoc.sigoc_web.fixtures;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AvancePartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.BloqueoObraPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.ConsultaObraPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.modules.obras.api.*;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.services.CalculoAvance;
import java.util.*;
public final class PuentesObrasPrueba {
 private PuentesObrasPrueba(){}
 public static ObraVista vista(Obra x){return new ObraVista(x.getIdObra(),x.getIdCliente(),x.getNombre(),x.getCliente(),x.getPresupuestoTotal(),x.getFechaInicioPlan(),x.getFechaFinPlan(),x.getEstado(),x.isActivo(),x.isOperable());}
 public static PartidaVista vista(Partida x){return new PartidaVista(x.getIdPartida(),x.getIdObra(),x.getNombre(),x.getUnidadMedida(),x.getMetradoPlanificado(),x.isActivo());}
 public static ConsultaObrasApi lectura(ConsultaObraPort p){return p==null?null:id->p.findById(id).map(PuentesObrasPrueba::vista);}
 public static BloqueoObrasApi bloqueo(BloqueoObraPort p){return p==null?null:new BloqueoObrasApi(){public Optional<ObraVista> findById(Integer id){return p.findById(id).map(PuentesObrasPrueba::vista);}public Optional<ObraVista> findByIdParaActualizar(Integer id){return p.findByIdParaActualizar(id).map(PuentesObrasPrueba::vista);}};}
 public static ConsultaPartidasApi partidas(PartidaPort p){return p==null?null:new ConsultaPartidasApi(){public Optional<PartidaVista> findPartida(Integer id){return p.findById(id).map(PuentesObrasPrueba::vista);}public List<PartidaVista> findActivasByObra(Integer id){return p.findActivasByObra(id).stream().map(PuentesObrasPrueba::vista).toList();}};}
 public static ConsultaAvancesApi avances(AvancePartidaPort a,PartidaPort p){return a==null?null:(id,corte)->CalculoAvance.valorizacionACorte(p.findActivasByObra(id),a.findActivosByObra(id),corte);}
 public static ConsultaAvanceValorizableApi valorizable(AvancePartidaPort a,PartidaPort p){return a==null || p==null?null:new com.sigoc.sigoc_web.modules.obras.application.ConsultaAvanceValorizable(p,a);}
}
