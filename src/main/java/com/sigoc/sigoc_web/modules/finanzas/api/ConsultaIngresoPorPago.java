package com.sigoc.sigoc_web.modules.finanzas.api;
import java.util.Optional;
/** Proyeccion del vinculo canonico ingreso.id_pago; no duplica el dato en Cobranza. */
public interface ConsultaIngresoPorPago { Optional<Integer> buscarId(Integer idPago); }
