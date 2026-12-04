package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsolidacionPago;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsultaEnlacePagable;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.GestionarCobranza;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.GestionarComprobante;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.GestionarTipoCambio;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.GestionarValorizacion;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.IntentosPago;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ProcesarPagoExterno;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ProcesarPagoTarjeta;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TipoCambio;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Valorizacion;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaTarjetaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TipoCambioPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ValorizacionPort;
import com.sigoc.sigoc_web.modules.finanzas.application.usecases.RegistrarFinanzasPorOrigen;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Ingreso;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.IngresoPort;
import com.sigoc.sigoc_web.modules.obras.domain.models.AvancePartida;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AvancePartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.fixtures.PuentesObrasPrueba;
import com.sigoc.sigoc_web.support.clientes.application.usecases.GestionarCliente;
import com.sigoc.sigoc_web.support.clientes.domain.models.Cliente;
import com.sigoc.sigoc_web.support.clientes.domain.ports.out.ClientePort;
import com.sigoc.sigoc_web.fixtures.PuentesClientesPrueba;

import com.sigoc.sigoc_web.fixtures.ObrasPrueba;
import com.sigoc.sigoc_web.shared.kernel.exceptions.AccesoDenegadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.PagoRechazadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.shared.kernel.ValidadorSigoc;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters.ComprobantePdfAdapter;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters.PasarelaSimuladaAdapter;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class FacturacionPagosTest {

    private static final Clock FIJO = Clock.fixed(Instant.parse("2026-11-10T15:00:00Z"), ZoneOffset.UTC);
    private static final UsuarioSesion ADMIN = new UsuarioSesion(1, "admin", "Admin", RolSistema.ADMIN, false);
    private static final UsuarioSesion GERENTE = new UsuarioSesion(5, "gerente", "Gerente", RolSistema.GERENTE, false);
    private static final UsuarioSesion RESIDENTE = new UsuarioSesion(2, "res", "Residente", RolSistema.RESIDENTE, false);
    private static final UsuarioSesion ALMACENERO = new UsuarioSesion(3, "alm", "Almacenero", RolSistema.ALMACENERO, false);
    private static final UsuarioSesion CONTADOR = new UsuarioSesion(4, "cont", "Contador", RolSistema.CONTADOR, false);

    @Test
    void validadorSigocValidaDniRucTelefonoSerieYPeriodo() {
        assertDoesNotThrow(() -> ValidadorSigoc.validarDni("74859612"));
        assertThrows(ReglaNegocioException.class, () -> ValidadorSigoc.validarDni("00000000"));
        assertThrows(ReglaNegocioException.class, () -> ValidadorSigoc.validarDni("1234567A"));

        assertDoesNotThrow(() -> ValidadorSigoc.validarRuc("20601234567"));
        assertDoesNotThrow(() -> ValidadorSigoc.validarRuc("10748596123"));
        assertThrows(ReglaNegocioException.class, () -> ValidadorSigoc.validarRuc("99601234567"));

        assertDoesNotThrow(() -> ValidadorSigoc.validarTelefono("952123456"));
        assertThrows(ReglaNegocioException.class, () -> ValidadorSigoc.validarTelefono("952-12345"));

        assertDoesNotThrow(() -> ValidadorSigoc.validarSerieComprobante("CV01-000001"));
        assertDoesNotThrow(() -> ValidadorSigoc.validarSerieComprobante("F001-000125"));
        assertDoesNotThrow(() -> ValidadorSigoc.validarSerieComprobante("B001-000001"));
        assertThrows(ReglaNegocioException.class, () -> ValidadorSigoc.validarSerieComprobante("FAC-123"));

        assertDoesNotThrow(() -> ValidadorSigoc.validarPeriodo("2026-11"));
        assertThrows(ReglaNegocioException.class, () -> ValidadorSigoc.validarPeriodo("2026-13"));
    }

    @Test
    void guardarClienteValidaDocumentosYDuplicadosSoloGerente() {
        ClientesFake clientePort = new ClientesFake();
        GestionarCliente uc = new GestionarCliente(clientePort);

        assertThrows(AccesoDenegadoException.class, () ->
                uc.guardar(RESIDENTE, null, "DNI", "74859612", "Ana Torres", "952123456", null, null));
        assertThrows(AccesoDenegadoException.class, () ->
                uc.guardar(ADMIN, null, "DNI", "74859612", "Ana Torres", "952123456", null, null));

        assertThrows(ReglaNegocioException.class, () ->
                uc.guardar(GERENTE, null, "DNI", "74859612", "Ana 123", "952123456", null, null));

        Cliente c = uc.guardar(GERENTE, null, "ruc", "20601234567", "Constructora Andes SAC", "952123456", "a@b.pe", "Lima");
        assertEquals("RUC", c.getTipoDocumento());
        assertThrows(ReglaNegocioException.class, () ->
                uc.guardar(GERENTE, null, "RUC", "20601234567", "Otra SAC", "952123456", null, null));
    }

    @Test
    void flujoAutomaticoValorizacionCv01PdfYPagoConIntegridad() {
        ObrasPrueba obraPort = obraOperable(1);
        PartidasFake partidaPort = new PartidasFake(1);
        AvancesFake avancePort = new AvancesFake();
        avancePort.datos.add(new AvancePartida(1, 1, LocalDate.of(2026, 10, 15), new BigDecimal("50.00"), "Ok", 2, true, null));
        avancePort.datos.add(new AvancePartida(2, 2, LocalDate.of(2026, 10, 20), new BigDecimal("50.00"), "Ok", 2, true, null));

        ValorizacionesFake valPort = new ValorizacionesFake();
        ComprobantesFake compPort = new ComprobantesFake();
        PagosFake pagoPort = new PagosFake();
        IngresosFake ingresoPort = new IngresosFake();
        TipoCambioFake tcPort = new TipoCambioFake();

        GestionarValorizacion regVal = new GestionarValorizacion(valPort, PuentesObrasPrueba.bloqueo(obraPort), PuentesObrasPrueba.valorizable(avancePort,partidaPort), FIJO);
        GestionarComprobante emComp = new GestionarComprobante(compPort, valPort,PuentesObrasPrueba.lectura(obraPort),PuentesClientesPrueba.consulta(new ClientesFake()), new ComprobantePdfAdapter(), FIJO, 72);
        PasarelaExternaFake externaPort = new PasarelaExternaFake(compPort);
        PasarelaTarjetaFake tarjetaPort = new PasarelaTarjetaFake();
        GestionarCobranza cobranza = new GestionarCobranza(pagoPort,PuentesObrasPrueba.lectura(obraPort), valPort, compPort,PuentesClientesPrueba.consulta(new ClientesFake()), tcPort, externaPort, FIJO, new ConsultaEnlacePagable(compPort, valPort,PuentesObrasPrueba.lectura(obraPort), FIJO, new IntentosPago(pagoPort, FIJO, 72)), new IntentosPago(pagoPort, FIJO, 72), new ConsolidacionPago(pagoPort, new RegistrarFinanzasPorOrigen(ingresoPort, null), compPort, valPort, FIJO));
        ProcesarPagoExterno pagoExterno = new ProcesarPagoExterno(pagoPort,PuentesObrasPrueba.lectura(obraPort), valPort, compPort, tcPort, externaPort, new com.sigoc.sigoc_web.fixtures.TransaccionesSinBd(), FIJO, null, new ConsultaEnlacePagable(compPort, valPort,PuentesObrasPrueba.lectura(obraPort), FIJO, new IntentosPago(pagoPort, FIJO, 72)), new IntentosPago(pagoPort, FIJO, 72), new ConsolidacionPago(pagoPort, new RegistrarFinanzasPorOrigen(ingresoPort, null), compPort, valPort, FIJO));
        ProcesarPagoTarjeta pagoTarjeta = new ProcesarPagoTarjeta(tarjetaPort, FIJO, null, new ConsultaEnlacePagable(compPort, valPort,PuentesObrasPrueba.lectura(obraPort), FIJO, new IntentosPago(pagoPort, FIJO, 72)), new IntentosPago(pagoPort, FIJO, 72), new ConsolidacionPago(pagoPort, new RegistrarFinanzasPorOrigen(ingresoPort, null), compPort, valPort, FIJO));

        assertThrows(AccesoDenegadoException.class, () ->
                regVal.registrar(ALMACENERO, 1, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), null));

        Valorizacion val = regVal.registrar(RESIDENTE, 1, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), null);
        assertEquals(1, val.getNumero());
        assertEquals(new BigDecimal("50.00"), val.getAvanceAcumulado());
        assertEquals(new BigDecimal("50.00"), val.getPorcentajeAvancePeriodo());
        assertEquals(new BigDecimal("250000.00"), val.getSubtotal());
        assertEquals(new BigDecimal("45000.00"), val.getIgv());
        assertEquals(new BigDecimal("295000.00"), val.getTotal());
        assertEquals("PENDIENTE", val.getEstado());

        assertThrows(ReglaNegocioException.class, () ->
                regVal.registrar(CONTADOR, 1, LocalDate.of(2026, 10, 15), LocalDate.of(2026, 11, 5), null));

        Comprobante comp = emComp.emitir(CONTADOR, val.getIdValorizacion(), null, null);
        assertEquals("CV01-000001", comp.getSerieNumero());
        assertEquals("COMPROBANTE_VALORIZACION", comp.getTipoComprobante());
        assertNotNull(comp.getCodigoPago());
        assertTrue(comp.getCodigoPago().length() >= 32);
        assertEquals(LocalDateTime.now(FIJO).plusHours(72), comp.getVenceEl());
        assertEquals(new BigDecimal("295000.00"), comp.getTotal());
        assertEquals("FACTURADA", valPort.findById(val.getIdValorizacion()).orElseThrow().getEstado());

        var pdf = emComp.generarPdf(CONTADOR, comp.getIdComprobante());
        assertTrue(pdf.contenido().length > 500);
        assertTrue(new String(pdf.contenido(), 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));

        assertThrows(ReglaNegocioException.class, () ->
                cobranza.registrarPagoInterno(CONTADOR, 1, val.getIdValorizacion(), comp.getIdComprobante(),
                        new BigDecimal("1.00"), "TRANSFERENCIA_SIMULADA", "OP-TAMPER"));

        assertThrows(ReglaNegocioException.class, () ->
                emComp.emitir(CONTADOR, val.getIdValorizacion(), null, null));

        assertThrows(PagoRechazadoException.class, () ->
                pagoTarjeta.cobrarTarjetaPublica(comp.getCodigoPago(), "4000000000000002", "JUAN PEREZ", "12/28", "123"));
        assertEquals(1, pagoPort.datos.size());
        assertEquals("RECHAZADO", pagoPort.datos.get(1).getEstado());
        assertEquals("0002", pagoPort.datos.get(1).getUltimos4());
        assertEquals(0, ingresoPort.datos.size());

        String linkAnterior = comp.getCodigoPago();
        Comprobante renovado = emComp.renovarEnlace(CONTADOR, comp.getIdComprobante());
        assertNotEquals(linkAnterior, renovado.getCodigoPago());

        Pago pago = pagoExterno.capturarPublico(renovado.getCodigoPago(), "ORDER-PP-1");
        assertEquals("PENDIENTE_CAPTURA", externaPort.estadoObservadoDuranteCaptura);
        assertEquals("APROBADO", pago.getEstado());
        assertEquals("PAYPAL_SANDBOX", pago.getPasarela());
        assertEquals(1, ingresoPort.datos.size());
        assertEquals(pago.getIdPago(), ingresoPort.datos.get(0).getIdPago());
        assertEquals(ingresoPort.datos.get(0).getIdIngreso(), pago.getIdIngresoGenerado());
        assertEquals("PAGADA", valPort.findById(val.getIdValorizacion()).orElseThrow().getEstado());
        assertEquals("PAGADO", compPort.findById(comp.getIdComprobante()).orElseThrow().getEstado());

        assertThrows(ReglaNegocioException.class, () ->
                pagoExterno.capturarPublico(renovado.getCodigoPago(), "ORDER-PP-1"));
    }

    @Test
    void cincoRechazosBloqueanElEnlaceTreintaMinutosYRenovarLoReinicia() {
        RelojMovil reloj = new RelojMovil();
        ObrasPrueba obraPort = obraOperable(1);
        PartidasFake partidaPort = new PartidasFake(1);
        AvancesFake avancePort = new AvancesFake();
        avancePort.datos.add(new AvancePartida(1, 1, LocalDate.of(2026, 10, 15), new BigDecimal("50.00"), "Ok", 2, true, null));
        avancePort.datos.add(new AvancePartida(2, 2, LocalDate.of(2026, 10, 20), new BigDecimal("50.00"), "Ok", 2, true, null));
        ValorizacionesFake valPort = new ValorizacionesFake();
        ComprobantesFake compPort = new ComprobantesFake();
        PagosFake pagoPort = new PagosFake();
        IngresosFake ingresoPort = new IngresosFake();
        PasarelaExternaFake externaPort = new PasarelaExternaFake(compPort);
        PasarelaTarjetaFake tarjetaPort = new PasarelaTarjetaFake();

        GestionarValorizacion regVal = new GestionarValorizacion(valPort, PuentesObrasPrueba.bloqueo(obraPort), PuentesObrasPrueba.valorizable(avancePort,partidaPort), reloj);
        GestionarComprobante emComp = new GestionarComprobante(compPort, valPort,PuentesObrasPrueba.lectura(obraPort),PuentesClientesPrueba.consulta(new ClientesFake()), new ComprobantePdfAdapter(), reloj, 72);
        ProcesarPagoExterno pagoExterno = new ProcesarPagoExterno(pagoPort,PuentesObrasPrueba.lectura(obraPort), valPort, compPort, new TipoCambioFake(), externaPort, new com.sigoc.sigoc_web.fixtures.TransaccionesSinBd(), reloj, null, new ConsultaEnlacePagable(compPort, valPort,PuentesObrasPrueba.lectura(obraPort), reloj, new IntentosPago(pagoPort, reloj, 72)), new IntentosPago(pagoPort, reloj, 72), new ConsolidacionPago(pagoPort, new RegistrarFinanzasPorOrigen(ingresoPort, null), compPort, valPort, reloj));
        ProcesarPagoTarjeta pagoTarjeta = new ProcesarPagoTarjeta(tarjetaPort, reloj, null, new ConsultaEnlacePagable(compPort, valPort,PuentesObrasPrueba.lectura(obraPort), reloj, new IntentosPago(pagoPort, reloj, 72)), new IntentosPago(pagoPort, reloj, 72), new ConsolidacionPago(pagoPort, new RegistrarFinanzasPorOrigen(ingresoPort, null), compPort, valPort, reloj));
        GestionarCobranza consulta = new GestionarCobranza(pagoPort,PuentesObrasPrueba.lectura(obraPort), valPort, compPort,PuentesClientesPrueba.consulta(new ClientesFake()), new TipoCambioFake(), externaPort, reloj, new ConsultaEnlacePagable(compPort, valPort,PuentesObrasPrueba.lectura(obraPort), reloj, new IntentosPago(pagoPort, reloj, 72)), new IntentosPago(pagoPort, reloj, 72), new ConsolidacionPago(pagoPort, new RegistrarFinanzasPorOrigen(ingresoPort, null), compPort, valPort, reloj));

        Valorizacion val = regVal.registrar(RESIDENTE, 1, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), null);
        Comprobante comp = emComp.emitir(CONTADOR, val.getIdValorizacion(), null, null);
        String codigo = comp.getCodigoPago();

        for (int i = 1; i <= 4; i++) {
            reloj.avanzar(Duration.ofMinutes(1));
            PagoRechazadoException ex = assertThrows(PagoRechazadoException.class, () ->
                    pagoTarjeta.cobrarTarjetaPublica(codigo, "4000000000000002", "JUAN PEREZ", "12/28", "123"));
            assertTrue(ex.getMessage().contains("Te quedan " + (5 - i)), ex.getMessage());
        }
        assertEquals(1, consulta.consultarEnlacePublico(codigo).intentosRestantes());

        reloj.avanzar(Duration.ofMinutes(1));
        PagoRechazadoException quinto = assertThrows(PagoRechazadoException.class, () ->
                pagoTarjeta.cobrarTarjetaPublica(codigo, "4000000000000002", "JUAN PEREZ", "12/28", "123"));
        assertTrue(quinto.getMessage().contains("bloqueado"), quinto.getMessage());
        assertTrue(consulta.consultarEnlacePublico(codigo).bloqueado());

        int intentosGuardados = pagoPort.datos.size();
        reloj.avanzar(Duration.ofMinutes(10));
        assertThrows(ReglaNegocioException.class, () ->
                pagoTarjeta.cobrarTarjetaPublica(codigo, "4111111111111111", "JUAN PEREZ", "12/28", "123"));
        assertThrows(ReglaNegocioException.class, () ->
                pagoExterno.crearOrdenPublica(codigo, "http://ok", "http://cancel"));
        assertEquals(intentosGuardados, pagoPort.datos.size());

        reloj.avanzar(Duration.ofMinutes(21));
        assertFalse(consulta.consultarEnlacePublico(codigo).bloqueado());
        assertEquals(5, consulta.consultarEnlacePublico(codigo).intentosRestantes());

        reloj.avanzar(Duration.ofMinutes(1));
        assertThrows(PagoRechazadoException.class, () ->
                pagoTarjeta.cobrarTarjetaPublica(codigo, "4000000000000002", "JUAN PEREZ", "12/28", "123"));
        assertEquals(4, consulta.consultarEnlacePublico(codigo).intentosRestantes());
        reloj.avanzar(Duration.ofMinutes(1));
        Comprobante renovado = emComp.renovarEnlace(CONTADOR, comp.getIdComprobante());
        assertEquals(5, consulta.consultarEnlacePublico(renovado.getCodigoPago()).intentosRestantes());

        Pago pago = pagoTarjeta.cobrarTarjetaPublica(renovado.getCodigoPago(), "4111111111111111", "JUAN PEREZ", "12/28", "123");
        assertEquals("APROBADO", pago.getEstado());
    }

    @Test
    void contadorActualizaTipoCambioYResidenteNo() {
        TipoCambioFake tcPort = new TipoCambioFake();
        GestionarTipoCambio tcUc = new GestionarTipoCambio(tcPort, FIJO);

        assertThrows(AccesoDenegadoException.class, () -> tcUc.actualizar(RESIDENTE, new BigDecimal("3.80")));
        TipoCambio tc = tcUc.actualizar(CONTADOR, new BigDecimal("3.785"));
        assertEquals(new BigDecimal("3.7850"), tc.getValor());
        assertEquals(CONTADOR.idUsuario(), tc.getIdUsuarioRegistro());
    }

    private static ObrasPrueba obraOperable(int id) {
        Obra obra = new Obra(id, "Hospital Norte", "MINSA", "Piura", new BigDecimal("500000"),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), "En Ejecución", true, null);
        return new ObrasPrueba() {
        // Doble unitario sin garantia de bloqueo de BD.
        @Override public Optional<Obra> findByIdParaActualizar(Integer id) { return findById(id); }

            @Override public List<Obra> findAllActivas() { return List.of(obra); }
            @Override public Optional<Obra> findById(Integer i) { return Objects.equals(i, id) ? Optional.of(obra) : Optional.empty(); }
            @Override public Obra guardar(Obra o) { return o; }
            @Override public void cerrar(Integer idObra) {}
            @Override public void desactivar(Integer idObra) {}
        };
    }

    private static final class PartidasFake implements PartidaPort {
        private final List<Partida> datos;
        PartidasFake(int idObra) {
            datos = List.of(
                    new Partida(1, idObra, "Cimentación", "m3", new BigDecimal("100"), new BigDecimal("60"), true, null),
                    new Partida(2, idObra, "Estructuras", "m2", new BigDecimal("200"), new BigDecimal("40"), true, null)
            );
        }
        @Override public List<Partida> findAllActivas() { return datos; }
        @Override public List<Partida> findActivasByObra(Integer idObra) { return datos; }
        @Override public Optional<Partida> findById(Integer id) { return datos.stream().filter(p -> Objects.equals(p.getIdPartida(), id)).findFirst(); }
        @Override public BigDecimal sumaPesosActivos(Integer idObra, Integer idEx) { return new BigDecimal("100"); }
        @Override public Partida guardar(Partida p) { return p; }
        @Override public void desactivar(Integer id) {}
    }

    private static final class AvancesFake implements AvancePartidaPort {
        final List<AvancePartida> datos = new ArrayList<>();
        @Override public List<AvancePartida> findActivosByPartida(Integer idPartida) { return datos; }
        @Override public List<AvancePartida> findActivosByObra(Integer idObra) { return datos; }
        @Override public List<AvancePartida> findAllActivos() { return datos; }
        @Override public Optional<AvancePartida> findUltimoActivoByPartida(Integer idPartida) { return Optional.empty(); }
        @Override public AvancePartida guardar(AvancePartida a) { datos.add(a); return a; }
    }

    private static final class ClientesFake implements ClientePort {
        final Map<Integer, Cliente> datos = new LinkedHashMap<>();
        int seq = 1;
        @Override public List<Cliente> findAllActivos() { return datos.values().stream().filter(Cliente::isActivo).toList(); }
        @Override public Optional<Cliente> findById(Integer id) { return Optional.ofNullable(datos.get(id)); }
        @Override public boolean existsByNumeroDocumento(String doc, Integer idEx) {
            return datos.values().stream().anyMatch(c -> c.getNumeroDocumento().equals(doc) && !Objects.equals(c.getIdCliente(), idEx));
        }
        @Override public Cliente guardar(Cliente c) { if (c.getIdCliente() == null) c.setIdCliente(seq++); datos.put(c.getIdCliente(), c); return c; }
        @Override public void desactivar(Integer id) { datos.get(id).setActivo(false); }
    }

    private static final class ValorizacionesFake implements ValorizacionPort {
        // Doble unitario sin garantia de bloqueo de BD.
        @Override public Optional<Valorizacion> findByIdParaActualizar(Integer id) { return findById(id); }

        final Map<Integer, Valorizacion> datos = new LinkedHashMap<>();
        int seq = 1;
        @Override public List<Valorizacion> findAllActivas() { return List.copyOf(datos.values()); }
        @Override public List<Valorizacion> findActivasByObra(Integer idObra) { return List.copyOf(datos.values()); }
        @Override public Optional<Valorizacion> findById(Integer id) { return Optional.ofNullable(datos.get(id)); }
        @Override public Valorizacion guardar(Valorizacion v) { if (v.getIdValorizacion() == null) v.setIdValorizacion(seq++); datos.put(v.getIdValorizacion(), v); return v; }
    }

    private static final class ComprobantesFake implements ComprobantePort {
        // Doble unitario sin garantia de bloqueo de BD.
        @Override public Optional<Comprobante> findByIdParaActualizar(Integer id) { return findById(id); }

        final Map<Integer, Comprobante> datos = new LinkedHashMap<>();
        int seq = 1;
        @Override public List<Comprobante> findAllActivos() { return List.copyOf(datos.values()); }
        @Override public Optional<Comprobante> findById(Integer id) { return Optional.ofNullable(datos.get(id)); }
        @Override public Optional<Comprobante> findActivoByValorizacion(Integer idVal) {
            return datos.values().stream().filter(c -> c.isActivo() && Objects.equals(c.getIdValorizacion(), idVal)).findFirst();
        }
        @Override public Optional<Comprobante> findBySerieNumero(String s) {
            return datos.values().stream().filter(c -> c.getSerieNumero().equals(s)).findFirst();
        }
        @Override public Optional<Comprobante> findByCodigoPago(String cod) {
            return datos.values().stream().filter(c -> c.isActivo() && Objects.equals(c.getCodigoPago(), cod)).findFirst();
        }
        @Override public Comprobante guardar(Comprobante c) { if (c.getIdComprobante() == null) c.setIdComprobante(seq++); datos.put(c.getIdComprobante(), c); return c; }
    }

    private static final class PagosFake implements PagoPort {
        @Override public java.util.List<java.time.LocalDateTime> findFechasRechazosPorOrigen(Integer c,java.time.LocalDateTime d,String o) {
            return findFechasRechazosDesde(c,d);
        }
        final Map<Integer, Pago> datos = new LinkedHashMap<>();
        int seq = 1;
        @Override public List<Pago> findAllActivos() { return List.copyOf(datos.values()); }
        @Override public List<Pago> findActivosByObra(Integer idObra) { return List.copyOf(datos.values()); }
        @Override public Optional<Pago> findById(Integer id) { return Optional.ofNullable(datos.get(id)); }
        @Override public Optional<Pago> findByCodigoOperacion(String cod) {
            return datos.values().stream().filter(p -> p.getCodigoOperacion().equals(cod)).findFirst();
        }
        @Override public Optional<Pago> findByIdCapturaExterna(String cap) {
            return datos.values().stream().filter(p -> Objects.equals(p.getIdCapturaExterna(), cap)).findFirst();
        }
        @Override public List<LocalDateTime> findFechasRechazosDesde(Integer idComp, LocalDateTime desde) {
            return datos.values().stream()
                    .filter(p -> "RECHAZADO".equals(p.getEstado()) && Objects.equals(p.getIdComprobante(), idComp))
                    .map(Pago::getFechaPago)
                    .filter(f -> desde == null || !f.isBefore(desde))
                    .sorted()
                    .toList();
        }
        @Override public Pago guardar(Pago p) { if (p.getIdPago() == null) p.setIdPago(seq++); datos.put(p.getIdPago(), p); return p; }
    }

    private static final class RelojMovil extends Clock {
        Instant ahora = Instant.parse("2026-11-10T15:00:00Z");
        void avanzar(Duration d) { ahora = ahora.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    private static final class IngresosFake implements IngresoPort {
        final List<Ingreso> datos = new ArrayList<>();
        int seq = 1;
        @Override public List<Ingreso> findAllActivos() { return datos; }
        @Override public List<Ingreso> findActivosByObra(Integer idObra) { return datos; }
        @Override public Ingreso guardar(Ingreso i) { i.setIdIngreso(seq++); datos.add(i); return i; }
    }

    private static final class TipoCambioFake implements TipoCambioPort {
        TipoCambio actual = new TipoCambio(1, "USD", "PEN", new BigDecimal("3.7500"), LocalDateTime.now(FIJO), 1);
        @Override public Optional<TipoCambio> findByPar(String o, String d) { return Optional.ofNullable(actual); }
        @Override public TipoCambio guardar(TipoCambio tc) { tc.setIdTipoCambio(1); actual = tc; return tc; }
    }

    private static final class PasarelaExternaFake implements PasarelaPagoExternaPort {
        @Override public void verificarVinculoOrden(String orden, String referencia, java.math.BigDecimal monto) {}
        private final ComprobantesFake comprobantes;
        String estadoObservadoDuranteCaptura;

        PasarelaExternaFake(ComprobantesFake comprobantes) {
            this.comprobantes = comprobantes;
        }

        @Override public boolean estaHabilitada() { return true; }
        @Override public String nombreProveedor() { return "PAYPAL_SANDBOX"; }
        @Override public OrdenExterna crearOrden(BigDecimal m, String mon, String ref, String desc, String ret, String can) {
            return new OrdenExterna("ORDER-PP-1", "CREATED", "https://sandbox.paypal.com/checkoutnow?token=ORDER-PP-1");
        }
        @Override public ResultadoCaptura capturarOrden(String idOrdenExterna) {
            estadoObservadoDuranteCaptura = comprobantes.datos.values().stream()
                    .findFirst().map(Comprobante::getEstado).orElse(null);
            return new ResultadoCaptura(true, "CAP-" + idOrdenExterna, new BigDecimal("78666.67"), "USD", "COMPLETED");
        }
    }

    private static final class PasarelaTarjetaFake implements PasarelaTarjetaPort {
        private final PasarelaSimuladaAdapter simulada = new PasarelaSimuladaAdapter(FIJO);
        @Override public ResultadoTarjeta cobrarTarjeta(String n, String t, String v, String c, BigDecimal m) {
            return simulada.cobrarTarjeta(n, t, v, c, m);
        }
    }
}
