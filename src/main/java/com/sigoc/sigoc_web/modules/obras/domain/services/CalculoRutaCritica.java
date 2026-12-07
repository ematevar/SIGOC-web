package com.sigoc.sigoc_web.modules.obras.domain.services;

import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.models.TipoDependencia;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Motor puro de Ruta Crítica (CPM) sobre días calendario inclusivos con soporte FS, SS, FF y SF.
 */
public final class CalculoRutaCritica {

    private CalculoRutaCritica() {
    }

    public record NodoCpm(
            Integer idPartida,
            boolean programada,
            boolean critica,
            long holguraDias,
            long diasImpacto,
            LocalDate inicioTemprano,
            LocalDate finTemprano,
            LocalDate inicioTardio,
            LocalDate finTardio,
            boolean conflictoPrecedencia
    ) {
    }

    public record ResultadoCpm(
            LocalDate fechaFinProyectada,
            long diasImpacto,
            Map<Integer, NodoCpm> nodos
    ) {
    }

    public static void validarSinCiclos(List<PartidaDependencia> existentes, PartidaDependencia nueva) {
        if (nueva.getIdPartidaOrigen() == null || nueva.getIdPartidaDestino() == null) {
            throw new ReglaNegocioException("Selecciona partidas válidas para la dependencia.");
        }
        if (nueva.getIdPartidaOrigen().equals(nueva.getIdPartidaDestino())) {
            throw new ReglaNegocioException("Una partida no puede depender de sí misma.");
        }
        Map<Integer, List<Integer>> ady = new HashMap<>();
        for (PartidaDependencia d : existentes) {
            if (!d.isActivo()) continue;
            ady.computeIfAbsent(d.getIdPartidaOrigen(), k -> new ArrayList<>()).add(d.getIdPartidaDestino());
        }
        // Si desde destino ya se puede alcanzar origen, agregar origen -> destino cerraría un ciclo.
        Queue<Integer> cola = new ArrayDeque<>();
        Set<Integer> visitados = new HashSet<>();
        cola.add(nueva.getIdPartidaDestino());
        visitados.add(nueva.getIdPartidaDestino());
        while (!cola.isEmpty()) {
            Integer actual = cola.poll();
            if (actual.equals(nueva.getIdPartidaOrigen())) {
                throw new ReglaNegocioException("La dependencia genera un ciclo en el cronograma.");
            }
            for (Integer sig : ady.getOrDefault(actual, List.of())) {
                if (visitados.add(sig)) {
                    cola.add(sig);
                }
            }
        }
    }

    public static ResultadoCpm calcular(LocalDate fechaFinPlanObra,
                                        List<Partida> partidas,
                                        List<PartidaDependencia> dependencias,
                                        Map<Integer, Long> atrasosPropios) {
        Map<Integer, Partida> programadas = new LinkedHashMap<>();
        Map<Integer, NodoCpm> resultado = new LinkedHashMap<>();

        for (Partida p : partidas) {
            if (!p.isActivo()) continue;
            if (p.getFechaInicioPlan() != null && p.getFechaFinPlan() != null
                    && !p.getFechaFinPlan().isBefore(p.getFechaInicioPlan())) {
                programadas.put(p.getIdPartida(), p);
            } else {
                resultado.put(p.getIdPartida(), new NodoCpm(
                        p.getIdPartida(), false, false, 0L, 0L, null, null, null, null, false));
            }
        }

        if (programadas.isEmpty()) {
            return new ResultadoCpm(fechaFinPlanObra, 0L, resultado);
        }

        Map<Integer, List<PartidaDependencia>> salientes = new HashMap<>();
        Map<Integer, Integer> gradoEntrada = new HashMap<>();
        for (Integer id : programadas.keySet()) {
            salientes.put(id, new ArrayList<>());
            gradoEntrada.put(id, 0);
        }
        for (PartidaDependencia d : dependencias) {
            if (!d.isActivo()) continue;
            if (programadas.containsKey(d.getIdPartidaOrigen()) && programadas.containsKey(d.getIdPartidaDestino())) {
                salientes.get(d.getIdPartidaOrigen()).add(d);
                gradoEntrada.merge(d.getIdPartidaDestino(), 1, Integer::sum);
            }
        }

        List<Integer> ordenTopologico = ordenarTopologicamente(programadas.keySet(), salientes, gradoEntrada);

        long inicioProyecto = Long.MAX_VALUE;
        Map<Integer, Long> duraciones = new HashMap<>();
        Map<Integer, Long> planInicio = new HashMap<>();
        Map<Integer, Long> planFin = new HashMap<>();
        for (Partida p : programadas.values()) {
            long s = p.getFechaInicioPlan().toEpochDay();
            long f = p.getFechaFinPlan().toEpochDay();
            planInicio.put(p.getIdPartida(), s);
            planFin.put(p.getIdPartida(), f);
            duraciones.put(p.getIdPartida(), ChronoUnit.DAYS.between(p.getFechaInicioPlan(), p.getFechaFinPlan()) + 1);
            if (s < inicioProyecto) {
                inicioProyecto = s;
            }
        }

        // Pase hacia adelante: ES y EF
        Map<Integer, Long> es = new HashMap<>();
        Map<Integer, Long> ef = new HashMap<>();
        for (Integer id : ordenTopologico) {
            es.put(id, inicioProyecto);
        }
        for (Integer u : ordenTopologico) {
            long esU = es.get(u);
            long efU = esU + duraciones.get(u) - 1;
            ef.put(u, efU);
            for (PartidaDependencia d : salientes.get(u)) {
                Integer v = d.getIdPartidaDestino();
                long durV = duraciones.get(v);
                long lag = d.getDesfaseDias();
                long candEsV = switch (d.getTipo()) {
                    case FS -> efU + 1 + lag;
                    case SS -> esU + lag;
                    case FF -> efU + lag - durV + 1;
                    case SF -> esU + lag - durV + 1;
                };
                if (candEsV > es.get(v)) {
                    es.put(v, candEsV);
                }
            }
        }

        long finProyectoCpm = Long.MIN_VALUE;
        for (long f : ef.values()) {
            if (f > finProyectoCpm) {
                finProyectoCpm = f;
            }
        }

        // Pase hacia atrás: LS y LF
        Map<Integer, Long> lf = new HashMap<>();
        Map<Integer, Long> ls = new HashMap<>();
        for (Integer id : ordenTopologico) {
            lf.put(id, finProyectoCpm);
        }
        for (int i = ordenTopologico.size() - 1; i >= 0; i--) {
            Integer u = ordenTopologico.get(i);
            long durU = duraciones.get(u);
            long lfU = lf.get(u);
            for (PartidaDependencia d : salientes.get(u)) {
                Integer v = d.getIdPartidaDestino();
                long lsV = ls.get(v);
                long lfV = lf.get(v);
                long lag = d.getDesfaseDias();
                long candLfU = switch (d.getTipo()) {
                    case FS -> lsV - 1 - lag;
                    case SS -> lsV - lag + durU - 1;
                    case FF -> lfV - lag;
                    case SF -> lfV - lag + durU - 1;
                };
                if (candLfU < lfU) {
                    lfU = candLfU;
                }
            }
            lf.put(u, lfU);
            ls.put(u, lfU - durU + 1);
        }

        // Conflictos de precedencia con fechas planificadas manualmente
        Set<Integer> conConflicto = new HashSet<>();
        for (Integer u : ordenTopologico) {
            long sU = planInicio.get(u);
            long fU = planFin.get(u);
            for (PartidaDependencia d : salientes.get(u)) {
                Integer v = d.getIdPartidaDestino();
                long sV = planInicio.get(v);
                long fV = planFin.get(v);
                long lag = d.getDesfaseDias();
                boolean violada = switch (d.getTipo()) {
                    case FS -> sV < fU + 1 + lag;
                    case SS -> sV < sU + lag;
                    case FF -> fV < fU + lag;
                    case SF -> fV < sU + lag;
                };
                if (violada) {
                    conConflicto.add(v);
                }
            }
        }

        // Propagación de atrasos reales/estimados a través del grafo
        Map<Integer, Long> projStart = new HashMap<>();
        Map<Integer, Long> projFinish = new HashMap<>();
        Map<Integer, Long> atrasos = new HashMap<>();
        for (Integer id : ordenTopologico) {
            long atraso = Math.max(0L, atrasosPropios == null ? 0L : atrasosPropios.getOrDefault(id, 0L));
            atrasos.put(id, atraso);
            projStart.put(id, planInicio.get(id));
            projFinish.put(id, planFin.get(id) + atraso);
        }
        for (Integer u : ordenTopologico) {
            long psU = projStart.get(u);
            long pfU = projFinish.get(u);
            for (PartidaDependencia d : salientes.get(u)) {
                Integer v = d.getIdPartidaDestino();
                long lag = d.getDesfaseDias();
                long spanV = (planFin.get(v) - planInicio.get(v)) + atrasos.get(v);
                TipoDependencia tipo = d.getTipo();
                if (tipo == TipoDependencia.FS || tipo == TipoDependencia.SS) {
                    long candPsV = (tipo == TipoDependencia.FS) ? pfU + 1 + lag : psU + lag;
                    if (candPsV > projStart.get(v)) {
                        projStart.put(v, candPsV);
                        projFinish.put(v, Math.max(projFinish.get(v), candPsV + spanV));
                    }
                } else {
                    long candPfV = (tipo == TipoDependencia.FF) ? pfU + lag : psU + lag;
                    if (candPfV > projFinish.get(v)) {
                        projFinish.put(v, candPfV);
                    }
                }
            }
        }

        long maxProjFinish = Long.MIN_VALUE;
        for (long pf : projFinish.values()) {
            if (pf > maxProjFinish) {
                maxProjFinish = pf;
            }
        }
        long diasImpactoObra = Math.max(0L, maxProjFinish - finProyectoCpm);
        LocalDate fechaFinProyectada = fechaFinPlanObra != null
                ? fechaFinPlanObra.plusDays(diasImpactoObra)
                : LocalDate.ofEpochDay(maxProjFinish);

        for (Integer id : programadas.keySet()) {
            long holgura = ls.get(id) - es.get(id);
            long impactoPartida = Math.max(0L, projFinish.get(id) - planFin.get(id));
            resultado.put(id, new NodoCpm(
                    id,
                    true,
                    holgura == 0L,
                    holgura,
                    impactoPartida,
                    LocalDate.ofEpochDay(es.get(id)),
                    LocalDate.ofEpochDay(ef.get(id)),
                    LocalDate.ofEpochDay(ls.get(id)),
                    LocalDate.ofEpochDay(lf.get(id)),
                    conConflicto.contains(id)
            ));
        }

        return new ResultadoCpm(fechaFinProyectada, diasImpactoObra, resultado);
    }

    private static List<Integer> ordenarTopologicamente(Set<Integer> nodos,
                                                        Map<Integer, List<PartidaDependencia>> salientes,
                                                        Map<Integer, Integer> gradoEntrada) {
        Queue<Integer> cola = new ArrayDeque<>();
        for (Integer id : nodos) {
            if (gradoEntrada.getOrDefault(id, 0) == 0) {
                cola.add(id);
            }
        }
        List<Integer> orden = new ArrayList<>(nodos.size());
        while (!cola.isEmpty()) {
            Integer u = cola.poll();
            orden.add(u);
            for (PartidaDependencia d : salientes.getOrDefault(u, List.of())) {
                Integer v = d.getIdPartidaDestino();
                int nuevoGrado = gradoEntrada.get(v) - 1;
                gradoEntrada.put(v, nuevoGrado);
                if (nuevoGrado == 0) {
                    cola.add(v);
                }
            }
        }
        if (orden.size() != nodos.size()) {
            throw new ReglaNegocioException("Existe un ciclo en las dependencias de la obra.");
        }
        return orden;
    }
}
