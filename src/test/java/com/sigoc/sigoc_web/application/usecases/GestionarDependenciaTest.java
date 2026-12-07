package com.sigoc.sigoc_web.application.usecases;

import com.sigoc.sigoc_web.domain.models.RolSistema;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.fixtures.ObrasPrueba;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaDependenciasPartida;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaMaterialPresupuestable;
import com.sigoc.sigoc_web.modules.obras.application.usecases.GestionarDependencia;
import com.sigoc.sigoc_web.modules.obras.application.usecases.GestionarPartida;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaMaterial;
import com.sigoc.sigoc_web.modules.obras.domain.models.TipoDependencia;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.DependenciaPartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaMaterialPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.AccesoDenegadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class GestionarDependenciaTest {

    private ObrasFake obraPort;
    private PartidasFake partidaPort;
    private DependenciasFake depPort;
    private AuditoriaFake auditoriaPort;
    private GestionarDependencia gestionarDependencia;
    private GestionarPartida gestionarPartida;

    private final Clock clock = Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneOffset.UTC);
    private final UsuarioSesion gerente = new UsuarioSesion(2, "ger", "Gerente", RolSistema.GERENTE, false);
    private final UsuarioSesion residente = new UsuarioSesion(3, "res", "Residente", RolSistema.RESIDENTE, false);
    private final UsuarioSesion contador = new UsuarioSesion(4, "cont", "Contador", RolSistema.CONTADOR, false);

    @BeforeEach
    void setUp() {
        obraPort = new ObrasFake();
        partidaPort = new PartidasFake();
        depPort = new DependenciasFake();
        auditoriaPort = new AuditoriaFake();

        gestionarDependencia = new GestionarDependencia(depPort, partidaPort, obraPort, auditoriaPort, clock);
        gestionarPartida = new GestionarPartida(
                partidaPort, obraPort, new PartidaMaterialFake(),
                id -> false, id -> true, depPort, auditoriaPort, clock);

        obraPort.datos.put(1, new Obra(1, "Obra 1", "Cliente", "Lima",
                new BigDecimal("10000"), LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31),
                "En Ejecución", true, null));

        var p1 = new Partida(1, 1, "Trazo", "m2", new BigDecimal("100"), new BigDecimal("30"), true, null);
        p1.setFechaInicioPlan(LocalDate.of(2026, 10, 1));
        p1.setFechaFinPlan(LocalDate.of(2026, 10, 5));
        var p2 = new Partida(2, 1, "Excavación", "m3", new BigDecimal("100"), new BigDecimal("40"), true, null);
        p2.setFechaInicioPlan(LocalDate.of(2026, 10, 6));
        p2.setFechaFinPlan(LocalDate.of(2026, 10, 10));
        var p3 = new Partida(3, 1, "Sin fechas", "m2", new BigDecimal("50"), new BigDecimal("30"), true, null);

        partidaPort.datos.put(1, p1);
        partidaPort.datos.put(2, p2);
        partidaPort.datos.put(3, p3);
    }

    @Test
    void permisosYAuditoriaAlCrearYEliminar() {
        assertThrows(AccesoDenegadoException.class, () ->
                gestionarDependencia.crear(contador, 1, 1, 2, TipoDependencia.FS, 0));

        var creada = gestionarDependencia.crear(residente, 1, 1, 2, TipoDependencia.FS, 1);
        assertNotNull(creada.getIdDependencia());
        assertEquals(1, gestionarDependencia.listarPorObra(contador, 1).size());
        assertEquals(1, gestionarDependencia.listarPorPartida(contador, 1).size());
        assertTrue(partidaPort.datos.get(1).isCritica());
        assertTrue(partidaPort.datos.get(2).isCritica());
        assertEquals("CREAR_DEPENDENCIA_PARTIDA", auditoriaPort.eventos.getLast().accion());

        assertThrows(AccesoDenegadoException.class, () ->
                gestionarDependencia.eliminar(contador, creada.getIdDependencia()));

        gestionarDependencia.eliminar(gerente, creada.getIdDependencia());
        assertTrue(gestionarDependencia.listarPorObra(gerente, 1).isEmpty());
        assertEquals("ELIMINAR_DEPENDENCIA_PARTIDA", auditoriaPort.eventos.getLast().accion());
    }

    @Test
    void validaFechasObligatoriasCiclosYBloqueoAlRetirarFechas() {
        // Partida 3 sin fechas no puede tener dependencias
        assertThrows(ReglaNegocioException.class, () ->
                gestionarDependencia.crear(gerente, 1, 1, 3, TipoDependencia.FS, 0));

        gestionarDependencia.crear(gerente, 1, 1, 2, TipoDependencia.FS, 0);

        // Duplicado y ciclo rechazados
        assertThrows(ReglaNegocioException.class, () ->
                gestionarDependencia.crear(gerente, 1, 1, 2, TipoDependencia.SS, 0));
        assertThrows(ReglaNegocioException.class, () ->
                gestionarDependencia.crear(gerente, 1, 2, 1, TipoDependencia.FS, 0));

        // No se pueden retirar fechas mientras haya dependencias activas
        assertThrows(ReglaNegocioException.class, () ->
                gestionarPartida.programar(gerente, 1, 1, null, null));
        assertThrows(ReglaNegocioException.class, () ->
                gestionarPartida.eliminar(gerente, 1));
    }

    private static final class ObrasFake implements ObrasPrueba {
        final Map<Integer, Obra> datos = new LinkedHashMap<>();
        @Override public List<Obra> findAllActivas() { return List.copyOf(datos.values()); }
        @Override public Optional<Obra> findById(Integer idObra) { return Optional.ofNullable(datos.get(idObra)); }
        @Override public Optional<Obra> findByIdParaActualizar(Integer idObra) { return findById(idObra); }
        @Override public Obra guardar(Obra obra) { return obra; }
        @Override public void desactivar(Integer idObra) {}
        @Override public void cerrar(Integer idObra) {}
    }

    private static final class PartidasFake implements PartidaPort {
        final Map<Integer, Partida> datos = new LinkedHashMap<>();
        @Override public List<Partida> findAllActivas() { return List.copyOf(datos.values()); }
        @Override public List<Partida> findActivasByObra(Integer idObra) {
            return datos.values().stream().filter(p -> p.isActivo() && idObra.equals(p.getIdObra())).toList();
        }
        @Override public Optional<Partida> findById(Integer idPartida) { return Optional.ofNullable(datos.get(idPartida)); }
        @Override public Optional<Partida> findByIdParaActualizar(Integer idPartida) { return findById(idPartida); }
        @Override public BigDecimal sumaPesosActivos(Integer idObra, Integer idPartidaExcluir) { return BigDecimal.ZERO; }
        @Override public Partida guardar(Partida partida) { datos.put(partida.getIdPartida(), partida); return partida; }
        @Override public void desactivar(Integer idPartida) { datos.get(idPartida).setActivo(false); }
    }

    private static final class DependenciasFake implements DependenciaPartidaPort {
        final Map<Integer, PartidaDependencia> datos = new LinkedHashMap<>();
        int seq = 1;
        @Override public List<PartidaDependencia> findActivasByObra(Integer idObra) {
            return datos.values().stream().filter(d -> d.isActivo() && idObra.equals(d.getIdObra())).toList();
        }
        @Override public List<PartidaDependencia> findActivasByPartida(Integer idPartida) {
            return datos.values().stream().filter(d -> d.isActivo()
                    && (idPartida.equals(d.getIdPartidaOrigen()) || idPartida.equals(d.getIdPartidaDestino()))).toList();
        }
        @Override public Optional<PartidaDependencia> findById(Integer idDependencia) {
            return Optional.ofNullable(datos.get(idDependencia));
        }
        @Override public boolean existeActiva(Integer idPartidaOrigen, Integer idPartidaDestino) {
            return datos.values().stream().anyMatch(d -> d.isActivo()
                    && idPartidaOrigen.equals(d.getIdPartidaOrigen()) && idPartidaDestino.equals(d.getIdPartidaDestino()));
        }
        @Override public boolean tieneDependenciasActivas(Integer idPartida) {
            return !findActivasByPartida(idPartida).isEmpty();
        }
        @Override public PartidaDependencia guardar(PartidaDependencia d) {
            if (d.getIdDependencia() == null) d.setIdDependencia(seq++);
            datos.put(d.getIdDependencia(), d);
            return d;
        }
        @Override public void desactivar(Integer idDependencia) {
            datos.get(idDependencia).setActivo(false);
        }
    }

    private static final class PartidaMaterialFake implements PartidaMaterialPort {
        @Override public List<PartidaMaterial> findActivosByPartida(Integer idPartida) { return List.of(); }
        @Override public Optional<PartidaMaterial> findById(Integer idPartidaMaterial) { return Optional.empty(); }
        @Override public PartidaMaterial guardarOActualizar(Integer idPartida, Integer idMaterial, BigDecimal c) { return null; }
        @Override public void desactivar(Integer idPartidaMaterial) {}
    }

    private static final class AuditoriaFake implements AuditoriaEventoPort {
        final List<AuditoriaEvento> eventos = new ArrayList<>();
        @Override public AuditoriaEvento registrar(AuditoriaEvento evento) { eventos.add(evento); return evento; }
        @Override public List<AuditoriaEvento> listarRecientes(String entidad, int limite) { return eventos; }
    }
}
