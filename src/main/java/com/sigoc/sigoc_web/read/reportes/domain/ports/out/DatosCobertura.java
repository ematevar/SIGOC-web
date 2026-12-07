package com.sigoc.sigoc_web.read.reportes.domain.ports.out;
import java.math.BigDecimal;
public record DatosCobertura(int id,String nombre,String unidad,BigDecimal stock,
        BigDecimal consumoSieteDias,BigDecimal demanda,BigDecimal costoUnitario) {}
