package com.sigoc.sigoc_web.domain.ports.out;
import java.math.BigDecimal;
/** Proyeccion de lectura para verificar la relacion 1:1, sin escribir movimientos. */
public interface ConsultaIntegridadPagoPort {
    record Informe(long pagosPorCaptura,long ingresosPorPago,boolean enlacesCorrectos) {}
    Informe comprobar(Integer idPago,Integer idIngreso,Integer idObra,BigDecimal monto,String captura);
}
