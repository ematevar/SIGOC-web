package com.sigoc.sigoc_web.modules.obras.api;
/** Lectura inmutable publicada por Obras, sin entidades de persistencia. */
public record PartidaVista(Integer idPartida,Integer idObra,String nombre,String unidadMedida,java.math.BigDecimal metradoPlanificado,boolean activo){
 public Integer getIdPartida(){return idPartida;}
 public Integer getIdObra(){return idObra;}
 public String getNombre(){return nombre;}
 public String getUnidadMedida(){return unidadMedida;}
 public java.math.BigDecimal getMetradoPlanificado(){return metradoPlanificado;}
 public boolean isActivo(){return activo;}
}
