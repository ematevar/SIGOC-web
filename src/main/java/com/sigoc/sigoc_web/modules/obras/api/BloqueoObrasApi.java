package com.sigoc.sigoc_web.modules.obras.api;
/** Conserva la transaccion del llamador; el bloqueo exige una TX activa. */
public interface BloqueoObrasApi extends ConsultaObrasApi{java.util.Optional<ObraVista> findByIdParaActualizar(Integer id);}
