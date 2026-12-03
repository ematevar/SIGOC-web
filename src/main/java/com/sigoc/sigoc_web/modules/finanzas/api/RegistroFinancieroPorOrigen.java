package com.sigoc.sigoc_web.modules.finanzas.api;
import java.math.BigDecimal;
import java.time.LocalDate;
/** Escritura de Finanzas por origen; participa en la TX del comando y devuelve solo IDs. */
public interface RegistroFinancieroPorOrigen {
    record Compra(Integer idObra,Integer idCompra,LocalDate fecha,String tipoComprobante,String numeroComprobante,BigDecimal monto) {}
    record Planilla(Integer idObra,Integer idCierre,LocalDate desde,LocalDate hasta,String trabajador,long dias,BigDecimal monto) {}
    record PagoAprobado(Integer idObra,Integer idPago,LocalDate fecha,String concepto,BigDecimal monto) {}
    Integer registrarCompra(Compra comando);
    Integer registrarPlanilla(Planilla comando);
    Integer registrarPagoAprobado(PagoAprobado comando);
}
