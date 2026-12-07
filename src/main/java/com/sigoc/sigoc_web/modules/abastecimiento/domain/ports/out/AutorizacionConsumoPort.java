package com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out;
import java.math.BigDecimal;
import java.time.LocalDate;
public interface AutorizacionConsumoPort {
    BigDecimal limite(Integer partida,Integer material,LocalDate hoy);
    long autorizar(Integer partida,Integer material,BigDecimal limite,LocalDate vence,String motivo,Integer usuario);
}
