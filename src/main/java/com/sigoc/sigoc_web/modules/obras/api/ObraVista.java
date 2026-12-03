package com.sigoc.sigoc_web.modules.obras.api;
/** Lectura inmutable publicada por Obras, sin entidades de persistencia. */
public record ObraVista(Integer idObra,Integer idCliente,String nombre,String cliente,java.math.BigDecimal presupuestoTotal,java.time.LocalDate fechaInicioPlan,java.time.LocalDate fechaFinPlan,String estado,boolean activo,boolean operable){
 public Integer getIdObra(){return idObra;}
 public Integer getIdCliente(){return idCliente;}
 public String getNombre(){return nombre;}
 public String getCliente(){return cliente;}
 public java.math.BigDecimal getPresupuestoTotal(){return presupuestoTotal;}
 public java.time.LocalDate getFechaInicioPlan(){return fechaInicioPlan;}
 public java.time.LocalDate getFechaFinPlan(){return fechaFinPlan;}
 public String getEstado(){return estado;}
 public boolean isActivo(){return activo;}
 public boolean isOperable(){return operable;}
}
