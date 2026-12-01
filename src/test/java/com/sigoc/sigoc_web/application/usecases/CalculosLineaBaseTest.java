package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.GestionarValorizacion;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ValorizacionPort;
import com.sigoc.sigoc_web.modules.personal.domain.models.Asistencia;
import com.sigoc.sigoc_web.modules.obras.application.usecases.GestionarAvance;
import com.sigoc.sigoc_web.modules.obras.domain.models.AvancePartida;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AvancePartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.fixtures.PuentesObrasPrueba;
import com.sigoc.sigoc_web.support.clientes.domain.models.Cliente;

import com.sigoc.sigoc_web.fixtures.ObrasPrueba;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.domain.ports.out.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** P4/P5: valores de referencia por proposito, sin sustituir las formulas actuales. */
class CalculosLineaBaseTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-10T12:00:00Z"), ZoneOffset.UTC);
    private static final UsuarioSesion ACTOR = new UsuarioSesion(2, "res", "Residente", RolSistema.RESIDENTE, false);

    @Test
    void avanceActualYValorizacionACorteConservanResultadosDistintosYDesempatePorId() {
        ObrasPrueba obras = mock(ObrasPrueba.class);
        PartidaPort partidas = mock(PartidaPort.class);
        AvancePartidaPort avances = mock(AvancePartidaPort.class);
        ValorizacionPort valorizaciones = mock(ValorizacionPort.class);
        Obra obra = new Obra(1, "Referencia", "Cliente", "Lima", new BigDecimal("1000.00"),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), "En Ejecución", true, null);
        when(obras.findById(1)).thenReturn(Optional.of(obra));
        when(partidas.findActivasByObra(1)).thenReturn(List.of(
                new Partida(1, 1, "A", "m2", BigDecimal.TEN, new BigDecimal("33.33"), true, null),
                new Partida(2, 1, "B", "m2", BigDecimal.TEN, new BigDecimal("66.67"), true, null)));
        AvancePartida anterior = avance(1, 1, 10, "50.00");
        AvancePartida empate = avance(2, 1, 10, "66.66");
        AvancePartida futuroAlCorte = avance(3, 1, 20, "90.00");
        AvancePartida segunda = avance(4, 2, 9, "12.34");
        when(avances.findActivosByObra(1)).thenReturn(List.of(futuroAlCorte, empate, segunda, anterior));
        when(avances.findUltimoActivoByPartida(1)).thenReturn(Optional.of(futuroAlCorte));
        when(avances.findUltimoActivoByPartida(2)).thenReturn(Optional.of(segunda));
        when(valorizaciones.findActivasByObra(1)).thenReturn(List.of());

        assertEquals(new BigDecimal("38.22"), new GestionarAvance(avances, partidas, obras, CLOCK)
                .obtenerAvanceObra(ACTOR, 1));
        var corte = new GestionarValorizacion(valorizaciones,PuentesObrasPrueba.bloqueo(obras),PuentesObrasPrueba.partidas(partidas),PuentesObrasPrueba.avances(avances,partidas), CLOCK)
                .previsualizar(ACTOR, 1, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 15));
        assertAll(() -> assertEquals(new BigDecimal("30.44"), corte.avanceAcumulado()),
                () -> assertEquals(new BigDecimal("30.44"), corte.porcentajeAvancePeriodo()),
                () -> assertEquals(new BigDecimal("304.40"), corte.subtotal()),
                () -> assertEquals(new BigDecimal("54.79"), corte.igv()),
                () -> assertEquals(new BigDecimal("359.19"), corte.total()));
    }

    @Test
    void obraSinPartidasDevuelveAvanceCeroConEscalaDos() {
        ObrasPrueba obras = mock(ObrasPrueba.class);
        PartidaPort partidas = mock(PartidaPort.class);
        Obra obra = new Obra(); obra.setActivo(true);
        when(obras.findById(7)).thenReturn(Optional.of(obra));
        when(partidas.findActivasByObra(7)).thenReturn(List.of());
        assertEquals(new BigDecimal("0.00"), new GestionarAvance(mock(AvancePartidaPort.class), partidas, obras, CLOCK)
                .obtenerAvanceObra(ACTOR, 7));
    }

    @ParameterizedTest
    @CsvSource(value = {"PRESENTE|true", " tardanza |true", "ASISTIO|true", "ASISTIÓ|true",
            "FALTA|false", "PERMISO|false", "OTRO|false", "NULL|false"}, delimiter = '|', nullValues = "NULL")
    void asistenciaValidaMantieneEstadosActualesIncluidosHeredados(String estado, boolean esperado) {
        Asistencia asistencia = new Asistencia(); asistencia.setEstado(estado);
        assertEquals(esperado, asistencia.esAsistenciaValida());
    }

    private static AvancePartida avance(int id, int partida, int dia, String porcentaje) {
        return new AvancePartida(id, partida, LocalDate.of(2026, 10, dia), new BigDecimal(porcentaje), null, 2, true, null);
    }
}
