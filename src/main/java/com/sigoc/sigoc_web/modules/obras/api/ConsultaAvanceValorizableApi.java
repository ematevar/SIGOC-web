package com.sigoc.sigoc_web.modules.obras.api;
import java.math.BigDecimal;
import java.time.LocalDate;
/** Resultado completo de una sola lectura de partidas y avances del propietario. */
public interface ConsultaAvanceValorizableApi {
 record Resumen(int partidas,BigDecimal porcentaje) {}
 Resumen resumenACorte(Integer idObra,LocalDate corte);
}
