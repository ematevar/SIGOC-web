package com.sigoc.sigoc_web.modules.obras;

import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.models.TipoDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.services.CalculoRutaCritica;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CalculoRutaCriticaTest {

    private static Partida partida(int id, LocalDate inicio, LocalDate fin) {
        Partida p = new Partida(id, 1, "P" + id, "m2", BigDecimal.TEN, BigDecimal.TEN, true, null);
        p.setFechaInicioPlan(inicio);
        p.setFechaFinPlan(fin);
        return p;
    }

    private static PartidaDependencia dep(int id, int origen, int destino, TipoDependencia tipo, int lag) {
        return new PartidaDependencia(id, 1, origen, destino, tipo, lag, true, null);
    }

    @Test
    void calculaRutaCriticaConFsYHolgurasEnParalelo() {
        // A: Oct 1..Oct 5 (5d) -> FS+0 -> B: Oct 6..Oct 10 (5d) => Total 10d (crítica)
        // C: Oct 1..Oct 6 (6d), sin sucesoras => holgura = 4d (no crítica)
        var pA = partida(1, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 5));
        var pB = partida(2, LocalDate.of(2026, 10, 6), LocalDate.of(2026, 10, 10));
        var pC = partida(3, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 6));
        var pSinFechas = partida(4, null, null);

        var res = CalculoRutaCritica.calcular(
                LocalDate.of(2026, 10, 31),
                List.of(pA, pB, pC, pSinFechas),
                List.of(dep(1, 1, 2, TipoDependencia.FS, 0)),
                Map.of()
        );

        assertTrue(res.nodos().get(1).critica());
        assertEquals(0L, res.nodos().get(1).holguraDias());
        assertTrue(res.nodos().get(2).critica());
        assertEquals(0L, res.nodos().get(2).holguraDias());

        assertFalse(res.nodos().get(3).critica());
        assertEquals(4L, res.nodos().get(3).holguraDias());
        assertEquals(LocalDate.of(2026, 10, 1), res.nodos().get(3).inicioTemprano());
        assertEquals(LocalDate.of(2026, 10, 6), res.nodos().get(3).finTemprano());
        assertEquals(LocalDate.of(2026, 10, 5), res.nodos().get(3).inicioTardio());
        assertEquals(LocalDate.of(2026, 10, 10), res.nodos().get(3).finTardio());

        assertFalse(res.nodos().get(4).programada());
        assertFalse(res.nodos().get(4).critica());
    }

    @Test
    void soportaFsConLagPositivoYNegativo() {
        // A: Oct 1..Oct 4 (4d). B: 3d.
        // FS+2 => ES_B = Oct 4 + 1 + 2 = Oct 7, EF_B = Oct 9.
        var pA = partida(1, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 4));
        var pB = partida(2, LocalDate.of(2026, 10, 7), LocalDate.of(2026, 10, 9));
        var resPos = CalculoRutaCritica.calcular(
                LocalDate.of(2026, 10, 31),
                List.of(pA, pB),
                List.of(dep(1, 1, 2, TipoDependencia.FS, 2)),
                Map.of()
        );
        assertEquals(LocalDate.of(2026, 10, 7), resPos.nodos().get(2).inicioTemprano());
        assertFalse(resPos.nodos().get(2).conflictoPrecedencia());

        // FS-1 => ES_B = Oct 4 + 1 - 1 = Oct 4, EF_B = Oct 6.
        var pBLead = partida(2, LocalDate.of(2026, 10, 4), LocalDate.of(2026, 10, 6));
        var resNeg = CalculoRutaCritica.calcular(
                LocalDate.of(2026, 10, 31),
                List.of(pA, pBLead),
                List.of(dep(1, 1, 2, TipoDependencia.FS, -1)),
                Map.of()
        );
        assertEquals(LocalDate.of(2026, 10, 4), resNeg.nodos().get(2).inicioTemprano());
        assertFalse(resNeg.nodos().get(2).conflictoPrecedencia());
    }

    @Test
    void soportaSsFfYSfConDesfases() {
        // A: Oct 1..Oct 5 (5d)
        // B (SS+2 de A): ES_B = Oct 3, dur 4d -> EF_B = Oct 6
        // C (FF+3 de A): EF_C >= Oct 5 + 3 = Oct 8, dur 2d -> ES_C = Oct 7, EF_C = Oct 8
        // D (SF+8 de A): EF_D >= Oct 1 + 8 = Oct 9, dur 3d -> ES_D = Oct 7, EF_D = Oct 9 (crítico)
        var pA = partida(1, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 5));
        var pB = partida(2, LocalDate.of(2026, 10, 3), LocalDate.of(2026, 10, 6));
        var pC = partida(3, LocalDate.of(2026, 10, 7), LocalDate.of(2026, 10, 8));
        var pD = partida(4, LocalDate.of(2026, 10, 7), LocalDate.of(2026, 10, 9));

        var res = CalculoRutaCritica.calcular(
                LocalDate.of(2026, 10, 31),
                List.of(pA, pB, pC, pD),
                List.of(
                        dep(1, 1, 2, TipoDependencia.SS, 2),
                        dep(2, 1, 3, TipoDependencia.FF, 3),
                        dep(3, 1, 4, TipoDependencia.SF, 8)
                ),
                Map.of()
        );

        assertEquals(LocalDate.of(2026, 10, 3), res.nodos().get(2).inicioTemprano());
        assertEquals(LocalDate.of(2026, 10, 6), res.nodos().get(2).finTemprano());
        assertEquals(3L, res.nodos().get(2).holguraDias());

        assertEquals(LocalDate.of(2026, 10, 7), res.nodos().get(3).inicioTemprano());
        assertEquals(LocalDate.of(2026, 10, 8), res.nodos().get(3).finTemprano());
        assertEquals(1L, res.nodos().get(3).holguraDias());

        assertEquals(LocalDate.of(2026, 10, 7), res.nodos().get(4).inicioTemprano());
        assertEquals(LocalDate.of(2026, 10, 9), res.nodos().get(4).finTemprano());
        assertEquals(0L, res.nodos().get(4).holguraDias());
        assertTrue(res.nodos().get(4).critica());
    }

    @Test
    void detectaConflictosDePrecedenciaSinModificarFechas() {
        var pA = partida(1, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 5));
        // B planificada Oct 4..Oct 6 viola FS+0 (debería iniciar >= Oct 6)
        var pB = partida(2, LocalDate.of(2026, 10, 4), LocalDate.of(2026, 10, 6));

        var res = CalculoRutaCritica.calcular(
                LocalDate.of(2026, 10, 31),
                List.of(pA, pB),
                List.of(dep(1, 1, 2, TipoDependencia.FS, 0)),
                Map.of()
        );

        assertFalse(res.nodos().get(1).conflictoPrecedencia());
        assertTrue(res.nodos().get(2).conflictoPrecedencia());
    }

    @Test
    void rechazaCiclosYAutodependencias() {
        var d1 = dep(1, 1, 2, TipoDependencia.FS, 0);
        var d2 = dep(2, 2, 3, TipoDependencia.FS, 0);

        assertThrows(ReglaNegocioException.class, () ->
                CalculoRutaCritica.validarSinCiclos(List.of(), dep(3, 1, 1, TipoDependencia.FS, 0)));
        assertThrows(ReglaNegocioException.class, () ->
                CalculoRutaCritica.validarSinCiclos(List.of(d1, d2), dep(3, 3, 1, TipoDependencia.FS, 0)));
    }

    @Test
    void propagaAtrasoDePartidaNoCriticaCuandoSuperaSuHolgura() {
        // Ruta crítica: A (Oct 1..5) -> B (Oct 6..10). Fin CPM = Oct 10.
        // Ruta paralela no crítica: C (Oct 1..7) -> D (Oct 8..8). Holgura C = 2d, D = 2d.
        var pA = partida(1, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 5));
        var pB = partida(2, LocalDate.of(2026, 10, 6), LocalDate.of(2026, 10, 10));
        var pC = partida(3, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 7));
        var pD = partida(4, LocalDate.of(2026, 10, 8), LocalDate.of(2026, 10, 8));
        var deps = List.of(
                dep(1, 1, 2, TipoDependencia.FS, 0),
                dep(2, 3, 4, TipoDependencia.FS, 0)
        );
        LocalDate finObra = LocalDate.of(2026, 10, 10);

        // Si C se atrasa 1 día (<= holgura 2d), no desplaza fin de obra
        var resAbsorbido = CalculoRutaCritica.calcular(finObra, List.of(pA, pB, pC, pD), deps, Map.of(3, 1L));
        assertEquals(0L, resAbsorbido.diasImpacto());
        assertEquals(finObra, resAbsorbido.fechaFinProyectada());

        // Si C se atrasa 5 días (> holgura 2d), C termina Oct 12 y empuja D a Oct 13 => impacto = 3 días
        var resDesborda = CalculoRutaCritica.calcular(finObra, List.of(pA, pB, pC, pD), deps, Map.of(3, 5L));
        assertEquals(3L, resDesborda.diasImpacto());
        assertEquals(LocalDate.of(2026, 10, 13), resDesborda.fechaFinProyectada());
        assertEquals(5L, resDesborda.nodos().get(4).diasImpacto());
    }
}
