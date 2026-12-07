package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.modules.obras.application.usecases.GestionarAvance;
import com.sigoc.sigoc_web.modules.obras.domain.models.AvancePartida;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;

import com.sigoc.sigoc_web.shared.kernel.exceptions.AccesoDenegadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AvancePartidaPort;
import com.sigoc.sigoc_web.fixtures.ObrasPrueba;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AvancesTest {

    private ObrasFake obraPort;
    private PartidasFake partidaPort;
    private AvancesFake avancePort;
    private GestionarAvance gestionarAvance;

    private final Clock clock = Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneOffset.UTC);
    private final UsuarioSesion admin = new UsuarioSesion(1, "admin", "Admin", RolSistema.ADMIN, false);
    private final UsuarioSesion gerente = new UsuarioSesion(2, "gerente", "Gerente", RolSistema.GERENTE, false);
    private final UsuarioSesion residente = new UsuarioSesion(3, "res", "Residente", RolSistema.RESIDENTE, false);
    private final UsuarioSesion almacenero = new UsuarioSesion(4, "alm", "Almacenero", RolSistema.ALMACENERO, false);

    @BeforeEach
    void setUp() {
        obraPort = new ObrasFake();
        partidaPort = new PartidasFake();
        avancePort = new AvancesFake();
        gestionarAvance = new GestionarAvance(avancePort, partidaPort, obraPort, clock);

        obraPort.datos.put(1, new Obra(1, "Colegio", "MINEDU", "Lima",
                new BigDecimal("100000"), LocalDate.of(2026, 9, 1), LocalDate.of(2027, 5, 31),
                "En Ejecución", true, null));
        partidaPort.datos.put(1, new Partida(1, 1, "Cimientos", "m3", new BigDecimal("100"), new BigDecimal("40.00"), true, null));
        partidaPort.datos.put(2, new Partida(2, 1, "Muros", "m2", new BigDecimal("200"), new BigDecimal("60.00"), true, null));
    }

    @Test
    void soloResidentePuedeRegistrarAvance() {
        LocalDate hoy = LocalDate.of(2026, 10, 15);
        assertThrows(AccesoDenegadoException.class,
                () -> gestionarAvance.registrar(admin, 1, hoy, new BigDecimal("10"), "ok"));
        assertThrows(AccesoDenegadoException.class,
                () -> gestionarAvance.registrar(gerente, 1, hoy, new BigDecimal("10"), "ok"));
        assertThrows(AccesoDenegadoException.class,
                () -> gestionarAvance.registrar(almacenero, 1, hoy, new BigDecimal("10"), "ok"));
    }

    @Test
    void validaFechaYPorcentajeYObraOperable() {
        LocalDate hoy = LocalDate.of(2026, 10, 15);
        assertThrows(ReglaNegocioException.class,
                () -> gestionarAvance.registrar(residente, 1, hoy.plusDays(1), new BigDecimal("10"), null));
        assertThrows(ReglaNegocioException.class,
                () -> gestionarAvance.registrar(residente, 1, hoy, new BigDecimal("-1"), null));
        assertThrows(ReglaNegocioException.class,
                () -> gestionarAvance.registrar(residente, 1, hoy, new BigDecimal("100.01"), null));

        obraPort.datos.get(1).setEstado("Finalizada");
        assertThrows(ReglaNegocioException.class,
                () -> gestionarAvance.registrar(residente, 1, hoy, new BigDecimal("10"), null));
    }

    @Test
    void rechazaFechaOPorcentajeRegresivoYCalculaAvancePonderado() {
        var r1 = gestionarAvance.registrar(residente, 1, LocalDate.of(2026, 10, 10), new BigDecimal("50"), "mitad");
        assertEquals(new BigDecimal("20.00"), r1.avanceObra());

        assertThrows(ReglaNegocioException.class,
                () -> gestionarAvance.registrar(residente, 1, LocalDate.of(2026, 10, 9), new BigDecimal("60"), null));
        assertThrows(ReglaNegocioException.class,
                () -> gestionarAvance.registrar(residente, 1, LocalDate.of(2026, 10, 12), new BigDecimal("49.99"), null));

        var r2 = gestionarAvance.registrar(residente, 2, LocalDate.of(2026, 10, 12), new BigDecimal("25"), "inicio muros");
        assertEquals(new BigDecimal("35.00"), r2.avanceObra());
        assertEquals(new BigDecimal("35.00"), gestionarAvance.obtenerAvanceObra(gerente, 1));
    }

    @Test void metradoAcumuladoCalculaPorcentajeYRechazaRetrocesosYExcesos() {
        LocalDate hoy=LocalDate.of(2026,10,15);
        var r=gestionarAvance.registrarMetrado(residente,2,hoy,new BigDecimal("50"),"medición");
        assertEquals(new BigDecimal("25.00"),r.avance().getPorcentajeAvance());
        assertEquals(new BigDecimal("15.00"),r.avanceObra());
        assertEquals(new BigDecimal("50"),r.avance().getMetradoEjecutado());
        assertThrows(ReglaNegocioException.class,()->gestionarAvance.registrarMetrado(residente,2,hoy,new BigDecimal("49"),null));
        assertThrows(ReglaNegocioException.class,()->gestionarAvance.registrarMetrado(residente,2,hoy,new BigDecimal("201"),null));
        assertThrows(AccesoDenegadoException.class,()->gestionarAvance.registrarMetrado(gerente,2,hoy,new BigDecimal("100"),null));
    }
    @Test void proyeccionCriticaImpactaFinSinSumarAtrasosParalelos() {
        var p1=partidaPort.datos.get(1);p1.setFechaInicioPlan(LocalDate.of(2026,10,1));p1.setFechaFinPlan(LocalDate.of(2026,10,10));
        var p2=partidaPort.datos.get(2);p2.setFechaInicioPlan(LocalDate.of(2026,10,1));p2.setFechaFinPlan(LocalDate.of(2026,10,5));
        var r=gestionarAvance.proyectar(gerente,1);
        assertEquals(15,r.diasImpacto());
        assertEquals(obraPort.datos.get(1).getFechaFinPlan().plusDays(15),r.fechaFinProyectada());
        assertTrue(r.partidas().stream().filter(x->x.idPartida()==1).findFirst().orElseThrow().critica());
        assertFalse(r.partidas().stream().filter(x->x.idPartida()==2).findFirst().orElseThrow().critica());
        assertEquals(5L,r.partidas().stream().filter(x->x.idPartida()==2).findFirst().orElseThrow().holguraDias());
    }

    @Test void unaMedicionParcialNoSeRedondeaACompletada() {
        LocalDate hoy=LocalDate.of(2026,10,15);
        var parcial=gestionarAvance.registrarMetrado(residente,2,hoy,new BigDecimal("199.9999"),null);
        assertEquals(new BigDecimal("99.99"),parcial.avance().getPorcentajeAvance());
        assertThrows(ReglaNegocioException.class,()->gestionarAvance.registrarMetrado(residente,2,hoy,new BigDecimal("199.99999"),null));
        assertEquals(new BigDecimal("100.00"),gestionarAvance.registrarMetrado(residente,2,hoy,new BigDecimal("200"),null).avance().getPorcentajeAvance());
    }

    private static final class ObrasFake implements ObrasPrueba {
        // Doble unitario sin garantia de bloqueo de BD.
        @Override public Optional<Obra> findByIdParaActualizar(Integer id) { return findById(id); }

        final Map<Integer, Obra> datos = new LinkedHashMap<>();
        @Override public List<Obra> findAllActivas() { return List.of(); }
        @Override public Optional<Obra> findById(Integer idObra) { return Optional.ofNullable(datos.get(idObra)); }
        @Override public Obra guardar(Obra obra) { return obra; }
        @Override public void desactivar(Integer idObra) {}
        @Override public void cerrar(Integer idObra) {}
    }

    private static final class PartidasFake implements PartidaPort {
        @Override public java.util.Optional<Partida> findByIdParaActualizar(Integer id) { return findById(id); }
        final Map<Integer, Partida> datos = new LinkedHashMap<>();
        @Override public List<Partida> findAllActivas() { return List.of(); }
        @Override public List<Partida> findActivasByObra(Integer idObra) {
            return datos.values().stream().filter(p -> p.isActivo() && Objects.equals(p.getIdObra(), idObra)).toList();
        }
        @Override public Optional<Partida> findById(Integer idPartida) { return Optional.ofNullable(datos.get(idPartida)); }
        @Override public BigDecimal sumaPesosActivos(Integer idObra, Integer idPartidaExcluir) { return BigDecimal.ZERO; }
        @Override public Partida guardar(Partida partida) { return partida; }
        @Override public void desactivar(Integer idPartida) {}
    }

    private static final class AvancesFake implements AvancePartidaPort {
        final List<AvancePartida> datos = new ArrayList<>();
        int seq = 1;
        @Override public List<AvancePartida> findActivosByPartida(Integer idPartida) {
            return datos.stream().filter(a -> a.isActivo() && Objects.equals(a.getIdPartida(), idPartida)).toList();
        }
        @Override public List<AvancePartida> findActivosByObra(Integer idObra) { return datos; }
        @Override public List<AvancePartida> findAllActivos() { return datos; }
        @Override public Optional<AvancePartida> findUltimoActivoByPartida(Integer idPartida) {
            return datos.stream()
                    .filter(a -> a.isActivo() && Objects.equals(a.getIdPartida(), idPartida))
                    .max(Comparator.comparing(AvancePartida::getFechaReporte).thenComparing(AvancePartida::getIdAvance));
        }
        @Override public AvancePartida guardar(AvancePartida avance) {
            avance.setIdAvance(seq++);
            datos.add(avance);
            return avance;
        }
    }
}
