package com.sigoc.sigoc_web.modules.abastecimiento.api.spi;
import java.math.BigDecimal;
/** Lectura de metadatos de Obras por un adaptador de integración. No publica entidades. */
public interface ConsultaPresupuestoConsumo {
    record Presupuesto(BigDecimal cantidad, BigDecimal avance) {}
    Presupuesto consultar(Integer partida, Integer material);
}
