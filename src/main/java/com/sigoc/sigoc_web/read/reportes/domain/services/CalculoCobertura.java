package com.sigoc.sigoc_web.read.reportes.domain.services;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosCobertura;
import com.sigoc.sigoc_web.read.reportes.api.TableroGerencial.Material;
import com.sigoc.sigoc_web.read.reportes.api.ComprasRequeridas;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
public final class CalculoCobertura {
    private CalculoCobertura() {}
    public static ComprasRequeridas calcular(List<DatosCobertura> datos,LocalDate corte) {
        List<Material> materiales=datos.stream().map(d->{
            BigDecimal promedio=d.consumoSieteDias().divide(new BigDecimal("7"),8,RoundingMode.HALF_UP);
            BigDecimal cobertura=promedio.signum()>0 ? d.stock().divide(promedio,2,RoundingMode.HALF_UP) : null;
            BigDecimal cantidad=d.demanda().subtract(d.stock()).max(BigDecimal.ZERO).setScale(2,RoundingMode.HALF_UP);
            BigDecimal costo=d.costoUnitario()==null?null:cantidad.multiply(d.costoUnitario()).setScale(2,RoundingMode.HALF_UP);
            return new Material(d.id(),d.nombre(),d.unidad(),d.stock(),promedio,cobertura,d.demanda(),cantidad,d.costoUnitario(),costo);
        }).sorted(Comparator.comparing(Material::diasCobertura,Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(Material::nombre)).toList();
        boolean completa=materiales.stream().noneMatch(m->m.cantidadComprar().signum()>0 && m.costoCompra()==null);
        BigDecimal total=completa?materiales.stream().map(Material::costoCompra).filter(Objects::nonNull).reduce(BigDecimal.ZERO,BigDecimal::add):null;
        return new ComprasRequeridas(corte,materiales,total==null?null:total.setScale(2,RoundingMode.HALF_UP));
    }
}
