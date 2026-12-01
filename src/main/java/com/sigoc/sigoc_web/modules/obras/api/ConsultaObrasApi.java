package com.sigoc.sigoc_web.modules.obras.api;
/** Conserva la transaccion del llamador; el bloqueo exige una TX activa. */
public interface ConsultaObrasApi{java.util.Optional<ObraVista> findById(Integer id);}
