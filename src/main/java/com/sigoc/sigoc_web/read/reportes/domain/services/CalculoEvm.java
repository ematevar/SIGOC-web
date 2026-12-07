package com.sigoc.sigoc_web.read.reportes.domain.services;

import com.sigoc.sigoc_web.read.reportes.api.TableroGerencial;
import com.sigoc.sigoc_web.read.reportes.api.TableroGerencial.*;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosEvm;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Motor puro. AC sólo usa egresos, nunca vuelve a sumar consumos o compras. */
public final class CalculoEvm {
    private static final BigDecimal CIEN = new BigDecimal("100");
    private CalculoEvm() {}
    public static BigDecimal dinero(BigDecimal valor) {return valor.setScale(2, RoundingMode.HALF_UP);}
    public static BigDecimal cociente(BigDecimal a, BigDecimal b) {
        return b.signum() > 0 ? a.divide(b, 8, RoundingMode.HALF_UP) : null;
    }
    public static BigDecimal plan(LocalDate inicio, LocalDate fin, LocalDate corte) {
        if (inicio == null || fin == null || fin.isBefore(inicio) || corte.isBefore(inicio)) return BigDecimal.ZERO;
        long duracion = ChronoUnit.DAYS.between(inicio, fin) + 1;
        long dias = Math.min(duracion, ChronoUnit.DAYS.between(inicio, corte) + 1);
        return BigDecimal.valueOf(dias).multiply(CIEN).divide(BigDecimal.valueOf(duracion), 8, RoundingMode.HALF_UP);
    }
    public static Indicadores indicadores(BigDecimal bac, BigDecimal pv, BigDecimal ev, BigDecimal ac,
                                          long duracion, boolean provisional) {
        BigDecimal spi = cociente(ev, pv), cpi = cociente(ev, ac);
        BigDecimal eac = cpi != null && cpi.signum() > 0 ? bac.divide(cpi, 2, RoundingMode.HALF_UP) : null;
        Long dias = spi != null && spi.signum() > 0
                ? Math.max(0L, (long)Math.ceil(duracion * (1.0 / spi.doubleValue() - 1.0))) : null;
        return new Indicadores(dinero(bac), dinero(pv), dinero(ev), dinero(ac), spi, cpi, eac,
                eac == null ? null : dinero(bac.subtract(eac)), dias, provisional);
    }
    public static TableroGerencial calcular(DatosEvm datos, LocalDate corte, BigDecimal factor) {
        if (factor == null || factor.compareTo(BigDecimal.ONE) < 0) throw new IllegalArgumentException("Factor de carga social mínimo: 1.00");
        Map<Integer,NavigableMap<LocalDate,DatosEvm.Avance>> indiceAvances = new HashMap<>();
        for (DatosEvm.Avance avance : datos.avances()) {
            indiceAvances.computeIfAbsent(avance.partida(),id -> new TreeMap<>())
                    .merge(avance.fecha(),avance,(a,b) -> a.id()>b.id()?a:b);
        }
        List<Obra> obras = datos.obras().stream().map(o -> obra(datos, o, corte, factor, indiceAvances)).toList();
        BigDecimal bac = BigDecimal.ZERO, pv = bac, ev = bac, ac = bac;
        long atraso = 0; boolean provisional = false, atrasoDesconocido = false;
        for (Obra o : obras) {
            Indicadores i = o.indicadores();
            bac = bac.add(i.presupuesto()); pv = pv.add(i.pv()); ev = ev.add(i.ev()); ac = ac.add(i.ac());
            provisional |= i.provisional();
            if (i.diasAtraso() == null) atrasoDesconocido = true; else atraso = Math.max(atraso, i.diasAtraso());
        }
        Indicadores total = indicadores(bac, pv, ev, ac, 0, provisional);
        total = new Indicadores(total.presupuesto(),total.pv(),total.ev(),total.ac(),total.spi(),total.cpi(),total.eac(),
                total.variacionTermino(),atrasoDesconocido ? null : atraso,total.provisional());
        return new TableroGerencial(corte, corte, factor, total, obras, List.of(), BigDecimal.ZERO.setScale(2));
    }
    private static Obra obra(DatosEvm datos, DatosEvm.Obra o, LocalDate corte, BigDecimal factor,
                             Map<Integer,NavigableMap<LocalDate,DatosEvm.Avance>> indiceAvances) {
        List<DatosEvm.Partida> partidas = datos.partidas().stream().filter(p -> p.obra() == o.id()).toList();
        List<DatosEvm.Costo> costos = datos.costos().stream().filter(c -> c.obra() == o.id()).toList();
        BigDecimal sinImputar = costos.stream().filter(c -> c.partida() == null && !c.fecha().isAfter(corte))
                .map(c -> costo(c, factor)).reduce(BigDecimal.ZERO, BigDecimal::add);
        NavigableMap<LocalDate,BigDecimal> costosAcumulados = new TreeMap<>();
        Map<Integer,BigDecimal> costosPorPartida = new HashMap<>();
        for (DatosEvm.Costo c : costos) {
            if(c.fecha().isAfter(corte))continue;
            BigDecimal monto=costo(c,factor);
            costosAcumulados.merge(c.fecha(),monto,BigDecimal::add);
            if(c.partida()!=null)costosPorPartida.merge(c.partida(),monto,BigDecimal::add);
        }
        BigDecimal acumulado=BigDecimal.ZERO;
        for(var entrada:costosAcumulados.entrySet()){acumulado=acumulado.add(entrada.getValue());entrada.setValue(acumulado);}
        BigDecimal sinPlan = partidas.stream().filter(p -> p.inicio() == null || p.fin() == null)
                .map(DatosEvm.Partida::peso).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pesoTotal = partidas.stream().map(DatosEvm.Partida::peso).reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean incompleta = sinPlan.signum() > 0 || pesoTotal.compareTo(CIEN) != 0;
        List<Partida> filas = partidas.stream().map(p -> {
            BigDecimal bac = o.presupuesto().multiply(p.peso()).divide(CIEN);
            BigDecimal plan = plan(p.inicio(), p.fin(), corte), real = avance(indiceAvances, p.id(), corte);
            BigDecimal ac = costosPorPartida.getOrDefault(p.id(),BigDecimal.ZERO);
            Indicadores i = indicadores(bac, bac.multiply(plan).divide(CIEN), bac.multiply(real).divide(CIEN), ac,
                    duracion(p.inicio(), p.fin()), incompleta || sinImputar.signum() > 0);
            return new Partida(p.id(),p.nombre(),p.peso(),p.inicio(),p.fin(),dinero(plan),real,p.critica(),i);
        }).toList();
        Punto actual=punto(indiceAvances,o,partidas,costosAcumulados,corte);
        BigDecimal pv=actual.pv(),ev=actual.ev(),ac=actual.ac();
        Indicadores indicadores = indicadores(o.presupuesto(),pv,ev,ac,duracion(o.inicio(),o.fin()),incompleta);
        List<Punto> curva = new ArrayList<>();
        LocalDate inicio = corte.isBefore(o.inicio()) ? corte : o.inicio();
        long salto = Math.max(1, (ChronoUnit.DAYS.between(inicio, corte) + 399) / 400);
        for (LocalDate fecha = inicio; !fecha.isAfter(corte); fecha = fecha.plusDays(salto)) curva.add(punto(indiceAvances, o, partidas, costosAcumulados, fecha));
        if (curva.isEmpty() || !curva.getLast().fecha().equals(corte)) curva.add(punto(indiceAvances,o,partidas,costosAcumulados,corte));
        long impacto = partidas.stream().filter(DatosEvm.Partida::critica).mapToLong(p -> {
            var ultimo=ultimo(indiceAvances,p.id(),corte);
            return com.sigoc.sigoc_web.shared.kernel.ProyeccionPlazo.dias(p.inicio(),p.fin(),corte,avance(indiceAvances,p.id(),corte),ultimo==null?null:ultimo.fecha());
        }).max().orElse(0);
        return new Obra(o.id(),o.nombre(),o.inicio(),o.fin(),indicadores,dinero(sinImputar),dinero(sinPlan),impacto,o.fin().plusDays(impacto),filas,curva);
    }
    private static Punto punto(Map<Integer,NavigableMap<LocalDate,DatosEvm.Avance>> indiceAvances,
                               DatosEvm.Obra o, List<DatosEvm.Partida> partidas,
                               NavigableMap<LocalDate,BigDecimal> costosAcumulados, LocalDate fecha) {
        BigDecimal pv = BigDecimal.ZERO, ev = pv;
        for (DatosEvm.Partida p : partidas) {
            BigDecimal bac = o.presupuesto().multiply(p.peso()).divide(CIEN);
            pv = pv.add(bac.multiply(plan(p.inicio(),p.fin(),fecha)).divide(CIEN));
            ev = ev.add(bac.multiply(avance(indiceAvances,p.id(),fecha)).divide(CIEN));
        }
        var costo=costosAcumulados.floorEntry(fecha);
        BigDecimal ac=costo==null?BigDecimal.ZERO:costo.getValue();
        return new Punto(fecha,dinero(pv),dinero(ev),dinero(ac));
    }
    private static DatosEvm.Avance ultimo(Map<Integer,NavigableMap<LocalDate,DatosEvm.Avance>> avances,int partida,LocalDate corte) {
        var porFecha=avances.get(partida);
        var entrada=porFecha==null?null:porFecha.floorEntry(corte);
        return entrada==null?null:entrada.getValue();
    }
    private static BigDecimal avance(Map<Integer,NavigableMap<LocalDate,DatosEvm.Avance>> avances, int partida, LocalDate corte) {
        var ultimo=ultimo(avances,partida,corte);
        return ultimo==null?BigDecimal.ZERO:ultimo.porcentaje();
    }
    private static BigDecimal costo(DatosEvm.Costo costo, BigDecimal factor) {
        return costo.monto().multiply("PLANILLA".equalsIgnoreCase(costo.tipo()) ? factor : BigDecimal.ONE);
    }
    private static long duracion(LocalDate inicio, LocalDate fin) {
        return inicio == null || fin == null ? 0 : Math.max(1, ChronoUnit.DAYS.between(inicio,fin) + 1);
    }
}
