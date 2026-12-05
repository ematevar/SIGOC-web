package com.sigoc.sigoc_web.modules.abastecimiento.api;

/** Materiales en o bajo su stock mínimo, sin publicar la entidad ni su costo. */
public interface ConsultaAlertasStockApi {

    java.util.List<AlertaStock> alertas();

    record AlertaStock(Integer idMaterial, String nombre, java.math.BigDecimal stockActual,
                       java.math.BigDecimal stockMinimo, String unidadMedida) {
    }
}
