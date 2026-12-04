package com.sigoc.sigoc_web.application.usecases;

import com.sigoc.sigoc_web.domain.models.RolSistema;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.obras.api.BloqueoObrasApi;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.modules.personal.application.usecases.EnrolarRostro;
import com.sigoc.sigoc_web.modules.personal.application.usecases.GestionarAsistencia;
import com.sigoc.sigoc_web.modules.personal.application.usecases.MarcarAsistenciaFacial;
import com.sigoc.sigoc_web.modules.personal.domain.models.*;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.*;
import com.sigoc.sigoc_web.shared.kernel.exceptions.*;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static com.sigoc.sigoc_web.modules.personal.domain.models.PasoVida.*;
import static org.junit.jupiter.api.Assertions.*;

class ReconocimientoFacialCasosUsoTest {

    private static final int ANA = 1;
    private static final int LUIS = 2;
    private static final LocalDate HOY = LocalDate.of(2026, 10, 15);

    private final UsuarioSesion residente = new UsuarioSesion(3, "res", "Residente", RolSistema.RESIDENTE, false);
    private final UsuarioSesion contador = new UsuarioSesion(4, "cont", "Contador", RolSistema.CONTADOR, false);

    private final RelojFake reloj = new RelojFake();
    private final MotorFake motor = new MotorFake();
    private final PlantillasFake plantillas = new PlantillasFake();
    private final EmpleadosFake empleados = new EmpleadosFake();
    private final AsistenciasFake asistencias = new AsistenciasFake();
    private final RetosFake retos = new RetosFake();
    private final AuditoriaFake auditoria = new AuditoriaFake();
    private boolean obraOperable = true;
    private final BloqueoObrasApi obras = new BloqueoObrasApi() {
        public Optional<ObraVista> findById(Integer id) {return Optional.of(new ObraVista(id, 1, "Colegio", "MINEDU", BigDecimal.TEN, HOY, HOY, "En Ejecución", true, obraOperable));}
        public Optional<ObraVista> findByIdParaActualizar(Integer id) {return findById(id);}
    };

    private final UmbralesBiometricos umbrales = UmbralesBiometricos.porDefecto();
    private final EnrolarRostro enrolar = new EnrolarRostro(plantillas, empleados, motor, auditoria, reloj, umbrales);
    private final MarcarAsistenciaFacial marcar = new MarcarAsistenciaFacial(plantillas, empleados, asistencias,
            obras, motor, retos, auditoria, reloj, umbrales);
    private final GestionarAsistencia manual = new GestionarAsistencia(asistencias, empleados, obras, reloj);

    @Test void facialRespetaLaFechaDeIngresoDelTrabajador() {
        enrolar.enrolar(residente,ANA,true,capturasEnrolamiento(ANA));
        empleados.datos.get(ANA).setFechaIngreso(HOY.plusDays(1));
        assertThrows(ReglaNegocioException.class,()->marcarComo(ANA,TipoMarcacion.ENTRADA,null));
        assertTrue(asistencias.datos.isEmpty());
    }

    @Test void enrolamientoExigePermisoConsentimientoYRostroUnicoPorTrabajador() {
        var capturas = capturasEnrolamiento(ANA);
        assertThrows(AccesoDenegadoException.class, () -> enrolar.enrolar(contador, ANA, true, capturas));
        assertThrows(ReglaNegocioException.class, () -> enrolar.enrolar(residente, ANA, false, capturas));
        assertThrows(ReglaNegocioException.class, () -> enrolar.enrolar(residente, 99, true, capturas));
        assertThrows(ReglaNegocioException.class,
                () -> enrolar.enrolar(residente, ANA, true, List.of(capturas.getFirst(), capturas.getFirst())),
                "foto repetida");
        assertTrue(plantillas.datos.isEmpty());

        var estado = enrolar.enrolar(residente, ANA, true, capturas);
        assertEquals(ANA, estado.idEmpleado());
        assertEquals(1, enrolar.estadoEnrolamiento(residente).size());
        assertEquals("ENROLAMIENTO_FACIAL", auditoria.ultima().accion());
        assertThrows(ReglaNegocioException.class,
                () -> enrolar.enrolar(residente, LUIS, true, capturasEnrolamiento(ANA)), "rostro de otro trabajador");

        enrolar.enrolar(residente, ANA, true, capturasEnrolamiento(ANA));
        assertEquals(1, plantillas.findAllActivas().size(), "reenrolar reemplaza la plantilla");

        enrolar.revocar(residente, ANA);
        assertTrue(enrolar.estadoEnrolamiento(residente).isEmpty());
        assertThrows(RecursoNoEncontradoException.class, () -> enrolar.revocar(residente, 99));
    }

    @Test void sinMotorNoSeEnrolaNiMarcaPeroSiSeRevocaYSeMarcaManualmente() {
        motor.disponible = false;
        assertThrows(ServicioNoDisponibleException.class,
                () -> enrolar.enrolar(residente, ANA, true, capturasEnrolamiento(ANA)));
        assertThrows(ServicioNoDisponibleException.class, () -> marcar.emitirReto(residente));
        enrolar.revocar(residente, ANA);
        assertNotNull(manual.registrar(residente, ANA, 1, HOY, LocalTime.of(8, 0), null, "PRESENTE"));
    }

    @Test void marcaEntradaYSalidaFacialSinDuplicar() {
        enrolar.enrolar(residente, ANA, true, capturasEnrolamiento(ANA));

        var entrada = marcarComo(ANA, TipoMarcacion.ENTRADA, null);
        assertEquals(ClasificacionCoincidencia.ACEPTADO, entrada.clasificacion());
        assertEquals(ANA, entrada.empleado().getIdEmpleado());
        assertEquals(MetodoMarcacion.FACIAL, entrada.asistencia().getMetodoEntrada());
        assertEquals(new BigDecimal("1.0000"), entrada.asistencia().getConfianzaEntrada());
        assertNull(entrada.asistencia().getHoraSalida());
        assertThrows(MarcacionFacialRechazadaException.class, () -> marcarComo(ANA, TipoMarcacion.ENTRADA, null));

        reloj.avanzar(Duration.ofHours(8));
        var salida = marcarComo(ANA, TipoMarcacion.SALIDA, null).asistencia();
        assertEquals(MetodoMarcacion.FACIAL, salida.getMetodoSalida());
        assertEquals(LocalTime.of(16, 0), salida.getHoraSalida());
        assertThrows(MarcacionFacialRechazadaException.class, () -> marcarComo(ANA, TipoMarcacion.SALIDA, null));
        assertEquals(1, asistencias.datos.size());
    }

    @Test void rechazaPermisoRetoReutilizadoObraInactivaYPeriodoCerrado() {
        enrolar.enrolar(residente, ANA, true, capturasEnrolamiento(ANA));
        assertThrows(AccesoDenegadoException.class, () -> marcar.emitirReto(contador));

        RetoVida reto = marcar.emitirReto(residente);
        assertEquals(FRENTE, reto.pasos().getFirst());
        marcar.marcar(residente, reto.idReto(), 1, TipoMarcacion.ENTRADA, capturas(reto, ANA), null);
        assertThrows(MarcacionFacialRechazadaException.class, () -> marcar.marcar(residente, reto.idReto(), 1,
                TipoMarcacion.SALIDA, capturas(reto, ANA), null));
        assertEquals("MARCACION_FACIAL_RECHAZADA", auditoria.ultima().accion());

        obraOperable = false;
        assertThrows(MarcacionFacialRechazadaException.class, () -> marcarComo(ANA, TipoMarcacion.SALIDA, null));
        obraOperable = true;
        asistencias.diasCerrados.add(HOY);
        assertThrows(MarcacionFacialRechazadaException.class, () -> marcarComo(ANA, TipoMarcacion.SALIDA, null));
    }

    @Test void rechazaPruebaDeVidaFallida() {
        enrolar.enrolar(residente, ANA, true, capturasEnrolamiento(ANA));
        RetoVida reto = marcar.emitirReto(residente);
        var estaticas = reto.pasos().stream().map(p -> new CapturaFacial(p, motor.imagen(ANA, FRENTE))).toList();
        assertThrows(MarcacionFacialRechazadaException.class,
                () -> marcar.marcar(residente, reto.idReto(), 1, TipoMarcacion.ENTRADA, estaticas, null));
        assertTrue(asistencias.datos.isEmpty());
    }

    @Test void coincidenciaDudosaPideConfirmacionYDesconocidoSeRechaza() {
        enrolar.enrolar(residente, ANA, true, capturasEnrolamiento(ANA));

        var desconocido = marcarComo(LUIS, TipoMarcacion.ENTRADA, null);
        assertEquals(ClasificacionCoincidencia.RECHAZADO, desconocido.clasificacion());
        assertNull(desconocido.empleado());
        assertNull(desconocido.asistencia());
        assertEquals("MARCACION_FACIAL_RECHAZADA", auditoria.ultima().accion());

        motor.similitud = 0.40;
        var dudosa = marcarComo(ANA, TipoMarcacion.ENTRADA, null);
        assertEquals(ClasificacionCoincidencia.DUDOSO, dudosa.clasificacion());
        assertEquals(ANA, dudosa.empleado().getIdEmpleado());
        assertNull(dudosa.asistencia());

        assertNotNull(marcarComo(ANA, TipoMarcacion.ENTRADA, ANA).asistencia());
    }

    @Test void edicionManualDeUnaMarcaFacialPasaAManual() {
        enrolar.enrolar(residente, ANA, true, capturasEnrolamiento(ANA));
        marcarComo(ANA, TipoMarcacion.ENTRADA, null);
        reloj.avanzar(Duration.ofHours(8));

        var conSalida = manual.registrar(residente, ANA, 1, HOY, LocalTime.of(8, 0), LocalTime.of(15, 0), "PRESENTE");
        assertEquals(MetodoMarcacion.FACIAL, conSalida.getMetodoEntrada(), "la entrada no cambió");
        assertEquals(MetodoMarcacion.MANUAL, conSalida.getMetodoSalida());

        var corregida = manual.registrar(residente, ANA, 1, HOY, LocalTime.of(7, 30), LocalTime.of(15, 0), "TARDANZA");
        assertEquals(MetodoMarcacion.MANUAL, corregida.getMetodoEntrada());
        assertNull(corregida.getConfianzaEntrada());
        assertEquals(1, asistencias.datos.size());
        assertThrows(ReglaNegocioException.class,
                () -> manual.registrar(residente, ANA, 1, HOY, LocalTime.of(8, 0), null, "PRESENTE"),
                "ya sin marcas faciales vuelve a aplicar la duplicidad");
    }

    // ---------- Apoyo ----------

    private ResultadoMarcacionFacial marcarComo(int persona, TipoMarcacion tipo, Integer confirmado) {
        RetoVida reto = marcar.emitirReto(residente);
        return marcar.marcar(residente, reto.idReto(), 1, tipo, capturas(reto, persona), confirmado);
    }

    private List<CapturaFacial> capturas(RetoVida reto, int persona) {
        return reto.pasos().stream().map(p -> new CapturaFacial(p, motor.imagen(persona, p))).toList();
    }

    private List<CapturaFacial> capturasEnrolamiento(int persona) {
        return List.of(new CapturaFacial(FRENTE, motor.imagen(persona, FRENTE)),
                new CapturaFacial(GIRO_DERECHA, motor.imagen(persona, GIRO_DERECHA)));
    }

    // ---------- Fakes ----------

    /** La "imagen" es {persona, paso}; con similitud menor que 1 simula una toma poco parecida a la plantilla. */
    private static final class MotorFake implements MotorReconocimientoFacialPort {
        boolean disponible = true;
        double similitud = 1;

        byte[] imagen(int persona, PasoVida paso) {
            return new byte[]{(byte) persona, (byte) paso.ordinal()};
        }

        @Override public boolean disponible() { return disponible; }
        @Override public String modelo() { return "FAKE"; }

        @Override public Optional<DeteccionRostro> analizar(byte[] imagen) {
            PasoVida paso = PasoVida.values()[imagen[1]];
            double narizX = paso == GIRO_IZQUIERDA ? 58 : paso == GIRO_DERECHA ? 42 : 50;
            double narizY = paso == INCLINAR_ARRIBA ? 50 : 55;
            float[] vector = new float[EmbeddingFacial.DIMENSION];
            vector[imagen[0]] = (float) similitud;
            vector[100] = (float) Math.sqrt(1 - similitud * similitud);
            return Optional.of(new DeteccionRostro(new PuntoFacial(40, 40), new PuntoFacial(60, 40),
                    new PuntoFacial(narizX, narizY), new PuntoFacial(43, 70), new PuntoFacial(57, 70),
                    0.95, new EmbeddingFacial(vector)));
        }
    }

    private static final class RelojFake extends Clock {
        private Instant ahora = Instant.parse("2026-10-15T08:00:00Z");

        void avanzar(Duration d) { ahora = ahora.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    private static final class PlantillasFake implements PlantillaFacialPort {
        final List<PlantillaFacial> datos = new ArrayList<>();

        @Override public Optional<PlantillaFacial> findActivaByEmpleado(Integer id) {
            return findAllActivas().stream().filter(p -> p.idEmpleado().equals(id)).findFirst();
        }
        @Override public List<PlantillaFacial> findAllActivas() { return List.copyOf(datos); }
        @Override public PlantillaFacial guardar(PlantillaFacial p) { datos.add(p); return p; }
        @Override public void desactivarPorEmpleado(Integer id, LocalDateTime fecha) {
            datos.removeIf(p -> p.idEmpleado().equals(id));
        }
    }

    private static final class EmpleadosFake implements EmpleadoPort {
        final Map<Integer, Empleado> datos = new LinkedHashMap<>();

        EmpleadosFake() {
            for (int id : new int[]{ANA, LUIS}) {
                datos.put(id, new Empleado(id, id == ANA ? "Ana" : "Luis", "1234567" + id, "Operario",
                        new BigDecimal("100"), HOY.minusMonths(1), true, null));
            }
        }
        @Override public List<Empleado> findAllActivos() { return List.copyOf(datos.values()); }
        @Override public Optional<Empleado> findById(Integer id) { return Optional.ofNullable(datos.get(id)); }
        @Override public boolean existsByDni(String dni, Integer idExcluir) { return false; }
        @Override public Empleado guardar(Empleado e) { return e; }
        @Override public void desactivar(Integer id) { datos.get(id).setActivo(false); }
    }

    private static final class AsistenciasFake implements AsistenciaPort {
        final List<Asistencia> datos = new ArrayList<>();
        final Set<LocalDate> diasCerrados = new HashSet<>();

        @Override public List<Asistencia> findAllActivas() { return datos; }
        @Override public List<Asistencia> findActivasByObra(Integer idObra) { return datos; }
        @Override public List<Asistencia> findActivasByObraYPeriodo(Integer o, LocalDate d, LocalDate h) { return datos; }
        @Override public Optional<Asistencia> findActivaByEmpleadoObraYFecha(Integer emp, Integer obra, LocalDate f) {
            return datos.stream().filter(a -> a.getIdEmpleado().equals(emp) && a.getIdObra().equals(obra)
                    && a.getFecha().equals(f)).findFirst();
        }
        @Override public boolean estaEnPeriodoCerrado(Integer idObra, LocalDate fecha) {
            return diasCerrados.contains(fecha);
        }
        @Override public Asistencia guardar(Asistencia a) {
            if (a.getIdAsistencia() == null) {
                a.setIdAsistencia(datos.size() + 1);
                datos.add(a);
            }
            return a;
        }
    }

    private static final class RetosFake implements RetoVidaPort {
        final Map<String, RetoVida> datos = new HashMap<>();

        @Override public void guardar(RetoVida reto) { datos.put(reto.idReto(), reto); }
        @Override public Optional<RetoVida> consumir(String id) { return Optional.ofNullable(datos.remove(id)); }
    }

    private static final class AuditoriaFake implements AuditoriaEventoPort {
        final List<AuditoriaEvento> datos = new ArrayList<>();

        AuditoriaEvento ultima() { return datos.getLast(); }
        @Override public AuditoriaEvento registrar(AuditoriaEvento e) { datos.add(e); return e; }
        @Override public List<AuditoriaEvento> listarRecientes(String accion, int limite) { return datos; }
    }
}
