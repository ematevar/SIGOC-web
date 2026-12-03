package com.sigoc.sigoc_web.modules.obras.api;
/** Conserva la transaccion del llamador; el bloqueo exige una TX activa. */
public interface ConsultaPartidasApi{java.util.Optional<PartidaVista> findPartida(Integer id); java.util.List<PartidaVista> findActivasByObra(Integer idObra);}
