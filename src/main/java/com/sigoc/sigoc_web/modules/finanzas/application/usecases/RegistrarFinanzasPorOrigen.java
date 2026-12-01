package com.sigoc.sigoc_web.modules.finanzas.application.usecases;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Material;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Egreso;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Ingreso;
import com.sigoc.sigoc_web.modules.finanzas.api.RegistroFinancieroPorOrigen;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.EgresoPort;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.IngresoPort;
/** Reglas de origen actuales; no aplica las restricciones de movimientos manuales. */
public final class RegistrarFinanzasPorOrigen implements RegistroFinancieroPorOrigen {
    private final IngresoPort ingresos;
    private final EgresoPort egresos;
    public RegistrarFinanzasPorOrigen(IngresoPort ingresos,EgresoPort egresos){
        this.ingresos=ingresos;this.egresos=egresos;
    }
    public Integer registrarCompra(Compra c){
        return egresos.guardar(new Egreso(null,c.idObra(),c.fecha(),"Material",
                "Compra "+c.tipoComprobante()+" "+c.numeroComprobante(),c.monto(),c.idCompra(),null,true,null)).getIdEgreso();
    }
    public Integer registrarPlanilla(Planilla c){
        String concepto="Planilla "+c.desde()+" al "+c.hasta()+": "+c.trabajador()+" ("+c.dias()+"d)";
        return egresos.guardar(new Egreso(null,c.idObra(),c.hasta(),"Planilla",truncar(concepto),c.monto(),null,c.idCierre(),true,null)).getIdEgreso();
    }
    public Integer registrarPagoAprobado(PagoAprobado c){
        return ingresos.guardar(new Ingreso(null,c.idObra(),c.idPago(),c.fecha(),truncar(c.concepto()),c.monto(),true,null)).getIdIngreso();
    }
    private static String truncar(String concepto){return concepto.length()>150?concepto.substring(0,150):concepto;}
}
