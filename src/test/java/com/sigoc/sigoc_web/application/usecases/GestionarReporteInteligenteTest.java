package com.sigoc.sigoc_web.application.usecases;

import com.sigoc.sigoc_web.domain.models.RolSistema;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.read.reportes.api.TipoReporteInteligente;
import com.sigoc.sigoc_web.read.reportes.application.usecases.GestionarReporteInteligente;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ClimaPort;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosAnaliticaPort;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosAnaliticaPort.*;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ExportadorReportePort;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GestionarReporteInteligenteTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 5);

    private final DatosAnaliticaPort datos = mock(DatosAnaliticaPort.class);
    private final ModelosAnaliticosPort modelos = mock(ModelosAnaliticosPort.class);
    private final ClimaPort clima = mock(ClimaPort.class);
    private final GestionarReporteInteligente reportes = new GestionarReporteInteligente(datos, modelos, clima,
            mock(ExportadorReportePort.class), Clock.fixed(Instant.parse("2026-12-05T12:00:00Z"), ZoneOffset.UTC));
    private final UsuarioSesion gerente = new UsuarioSesion(1, "g", "G", RolSistema.GERENTE, false);

    private List<List<Object>> filas(TipoReporteInteligente tipo) {
        return reportes.generar(gerente, tipo).reporte().filas();
    }

    @Test
    void soloGerenciaYContabilidad() {
        var almacenero = new UsuarioSesion(2, "a", "A", RolSistema.ALMACENERO, false);
        assertThrows(RuntimeException.class,
                () -> reportes.generar(almacenero, TipoReporteInteligente.FLUJO_CAJA));
        verifyNoInteractions(datos, modelos, clima);
    }

    @Test
    void riesgoUsaAvanceAsistenciaYClimaSinEnviarNombres() {
        when(datos.obrasEnCurso(HOY)).thenReturn(List.of(
                new AvanceObra(4, "Puente", "Arequipa", HOY.minusDays(50), HOY.plusDays(50), 20, 0.6),
                new AvanceObra(9, "Futura", "Lima", HOY.plusDays(1), HOY.plusDays(30), 0, null)));
        when(clima.lluviaProximaSemana("Arequipa")).thenReturn(Optional.of(new ClimaPort.Pronostico("Arequipa", 5)));
        when(modelos.riesgoAtraso(anyList())).thenReturn(Map.of("4", 0.9));

        var filas = filas(TipoReporteInteligente.RIESGO_ATRASO);

        ArgumentCaptor<List<FactoresObra>> enviado = ArgumentCaptor.captor();
        verify(modelos).riesgoAtraso(enviado.capture());
        assertEquals(List.of(new FactoresObra("4", 0.5, 0.3, 0.6, 5)), enviado.getValue());
        assertEquals(1, filas.size(), "las obras que aún no empiezan no se evalúan");
        assertEquals(List.of("Puente", 50.0, 20.0, 60.0, "5 (Arequipa)", 90.0, "Alto",
                "Revisar el cronograma y reforzar las partidas atrasadas."), filas.getFirst());
    }

    @Test
    void abastecimientoProyectaLaDemandaYSugiereLaCompra() {
        when(datos.consumosPorMaterial(any(), eq(HOY))).thenReturn(List.of(
                new ConsumoStock(1, "Cemento", "bls", 10, 5, HOY.minusDays(1), 20),
                new ConsumoStock(1, "Cemento", "bls", 10, 5, HOY.minusDays(8), 20),
                new ConsumoStock(1, "Cemento", "bls", 10, 5, HOY.minusDays(15), 20),
                new ConsumoStock(2, "Clavos", "kg", 1, 4, null, 0)));
        when(modelos.tendencias(anyList(), eq(4))).thenReturn(
                Map.of("1", new Tendencia("1", 1, new double[]{20, 20, 20, 20})));

        var filas = filas(TipoReporteInteligente.ABASTECIMIENTO);

        assertEquals(List.of("Cemento", "bls", 10.0, 80.0, 0.5, 75.0, "Comprar de inmediato"), filas.get(0));
        assertEquals(List.of("Clavos", "kg", 1.0, "Sin historial", "Sin historial", 3.0, "Reponer hasta el mínimo"),
                filas.get(1));
    }

    @Test
    void anomaliasExigeDatosSuficientesYExplicaElMotivo() {
        List<Compra> compras = IntStream.rangeClosed(1, 20)
                .mapToObj(i -> new Compra(i, "F-" + i, HOY, 1, "Cemento", 10, i == 7 ? 90 : 30)).toList();
        when(datos.compras(any(), eq(HOY))).thenReturn(compras);
        when(modelos.anomalias(anyList())).thenReturn(new Anomalias(true, List.of(
                new Anomalia("7", 0.8, true, 1), new Anomalia("8", 0.4, false, 0))));

        var resultado = reportes.generar(gerente, TipoReporteInteligente.ANOMALIAS);

        assertEquals(List.of(List.of("Compra", HOY.toString(), "F-7", "Cemento", 10.0, 90.0, 80.0, "Precio inusual")),
                resultado.reporte().filas());
        assertTrue(resultado.notas().stream().anyMatch(n -> n.startsWith("Datos insuficientes de consumos")));
        verify(modelos, times(1)).anomalias(anyList());
    }

    @Test
    void flujoDeCajaProyectaSoloConTresMesesCompletos() {
        when(datos.movimientosCaja(LocalDate.of(2025, 12, 1), LocalDate.of(2026, 11, 30))).thenReturn(List.of(
                new Movimiento(true, LocalDate.of(2026, 9, 3), 100),
                new Movimiento(false, LocalDate.of(2026, 11, 3), 40)));
        when(modelos.tendencias(anyList(), eq(3))).thenReturn(Map.of(
                "ingresos", new Tendencia("ingresos", 0, new double[]{10, 10, 10}),
                "egresos", new Tendencia("egresos", 0, new double[]{25, 5, 5})));

        var filas = filas(TipoReporteInteligente.FLUJO_CAJA);

        assertEquals(6, filas.size());
        assertEquals(List.of("2026-10", "Registrado", 0.0, 0.0, 0.0, "—"), filas.get(1));
        assertEquals(List.of("2026-12", "Proyectado", 10.0, 25.0, -15.0, "Déficit"), filas.get(3));

        reset(datos, modelos);
        when(datos.movimientosCaja(any(), any())).thenReturn(List.of());
        assertTrue(filas(TipoReporteInteligente.FLUJO_CAJA).isEmpty());
        verifyNoInteractions(modelos);
    }

    @Test
    void personalNoEnviaNombresAlModelo() {
        when(datos.personal(any(), eq(HOY))).thenReturn(IntStream.rangeClosed(1, 8)
                .mapToObj(i -> new Persona(i, "Persona " + i, "Operario", 20, i == 3 ? 5 : 20, 40, 4)).toList());
        when(modelos.anomalias(anyList())).thenReturn(new Anomalias(true, List.of(new Anomalia("3", 0.75, true, 0))));

        var filas = filas(TipoReporteInteligente.PERSONAL);

        ArgumentCaptor<List<Muestra>> enviado = ArgumentCaptor.captor();
        verify(modelos).anomalias(enviado.capture());
        assertEquals("3", enviado.getValue().get(2).id());
        assertEquals(List.of("Persona 3", "Operario", 20, 25.0, 10.0, 75.0, "Asistencia distinta"), filas.getFirst());
    }
}
