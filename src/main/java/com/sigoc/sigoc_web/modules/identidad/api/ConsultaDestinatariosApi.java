package com.sigoc.sigoc_web.modules.identidad.api;

import com.sigoc.sigoc_web.domain.models.RolSistema;

/** Identificadores de las cuentas activas de ciertos roles; no publica datos personales. */
public interface ConsultaDestinatariosApi { java.util.List<Integer> idsActivos(java.util.Set<RolSistema> roles); }
