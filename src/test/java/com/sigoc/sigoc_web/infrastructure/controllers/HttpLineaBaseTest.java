package com.sigoc.sigoc_web.infrastructure.controllers;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Pago;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoExternoUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.models.CierrePlanilla;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarPlanillaUseCase;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.CompraMaterial;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.GestionarCompraUseCase;
import com.sigoc.sigoc_web.modules.finanzas.domain.models.Egreso;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.in.GestionarEgresoUseCase;
import com.sigoc.sigoc_web.modules.identidad.domain.models.Usuario;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.AdministracionUsuariosPort;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.ConsultaUsuarioSesionPort;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.CredencialesUsuarioPort;
import com.sigoc.sigoc_web.support.clientes.domain.models.Cliente;
import com.sigoc.sigoc_web.support.clientes.domain.ports.in.GestionarClienteUseCase;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;

import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;
import com.sigoc.sigoc_web.support.autorizacion.api.SesionHttp;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.sigoc.sigoc_web.infrastructure.MySqlPropiedadesPrueba;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Router/interceptor/serializacion reales; las entradas de negocio se aislan de la BD. */
@org.springframework.test.annotation.DirtiesContext(classMode=org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@Testcontainers
class HttpLineaBaseTest {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36").withDatabaseName("httplineabasetest").withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci");
    @DynamicPropertySource static void base(DynamicPropertyRegistry r) { MySqlPropiedadesPrueba.registrar(r, MYSQL); }

    @Autowired WebApplicationContext context;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;
    @MockitoBean(extraInterfaces={AdministracionUsuariosPort.class,CredencialesUsuarioPort.class}) ConsultaUsuarioSesionPort usuarios;
    @MockitoBean AuditoriaEventoPort auditoria;
    @MockitoBean GestionarCompraUseCase compras;
    @MockitoBean GestionarClienteUseCase clientes;
    @MockitoBean GestionarEgresoUseCase egresos;
    @MockitoBean GestionarPlanillaUseCase planillas;
    @MockitoBean ProcesarPagoExternoUseCase externos;
    @MockitoBean com.sigoc.sigoc_web.modules.cobranza.api.RecuperarCapturaUseCase recuperacion;
    private MockMvc mvc;
    private static final UsuarioSesion ACTOR = new UsuarioSesion(4,"cont","Contador",RolSistema.CONTADOR,false);

    @BeforeEach void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        Usuario usuario = new Usuario(); usuario.setIdUsuario(4); usuario.setUsername("cont");
        usuario.setRol("CONTADOR"); usuario.setActivo(true);
        when(usuarios.findHabilitadoByLogin("cont")).thenReturn(Optional.of(usuario));
    }

    @Test void manifiestoDeRutasCoincideConLosControladoresRegistrados() throws Exception {
        SortedSet<String> actual = new TreeSet<>();
        mappings.getHandlerMethods().forEach((mapping, handler) -> {
            if (handler.getBeanType().getPackageName().startsWith("com.sigoc.sigoc_web.")
                    && org.springframework.core.annotation.AnnotatedElementUtils.hasAnnotation(handler.getBeanType(), org.springframework.stereotype.Controller.class)) {
                mapping.getMethodsCondition().getMethods().forEach(method ->
                        mapping.getPatternValues().forEach(path -> actual.add(method.name()+" "+path)));
            }
        });
        assertFalse(actual.isEmpty(), "Una seleccion vacia no caracteriza el router");
        assertEquals(referencia("http-routes.txt"), actual);
    }

    @Test void matrizDeTodosLosPermisosMantieneLosPerfilesActuales() throws Exception {
        SortedSet<String> actual = Arrays.stream(PoliticaAcceso.Permiso.values())
                .map(p -> p.name()+"="+p.rolesPermitidos().stream().map(Enum::name).sorted().collect(Collectors.joining(",")))
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(referencia("permissions.txt"), actual);
    }

    @Test void sinSesionDevuelve401YSinCsrfDevuelve403SinEjecutarElComando() throws Exception {
        mvc.perform(get("/api/compras")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        mvc.perform(post("/api/compras").session(sesion()).contentType("application/json").content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        verifyNoInteractions(compras);
    }

    @Test void rutasBiometricasExigenSesionCsrfYPermiso() throws Exception {
        String captura = "{\"paso\":\"FRENTE\",\"imagenBase64\":\"/9j/\"}";
        var comandos = Map.of(
                "/api/empleados/500/rostro", "{\"consentimiento\":true,\"capturas\":[" + captura + "]}",
                "/api/asistencias/facial/retos", "{}",
                "/api/asistencias/facial",
                "{\"idReto\":\"r\",\"idObra\":100,\"tipo\":\"ENTRADA\",\"capturas\":[" + captura + "]}");

        mvc.perform(get("/api/empleados/rostros")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/empleados/500/rostro")).andExpect(status().isUnauthorized());
        for (var comando : comandos.entrySet()) {
            mvc.perform(post(comando.getKey()).contentType("application/json").content(comando.getValue()))
                    .andExpect(status().isUnauthorized());
            mvc.perform(post(comando.getKey()).session(sesion()).contentType("application/json")
                            .content(comando.getValue()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("CSRF")));
            mvc.perform(post(comando.getKey()).session(sesion()).header("X-CSRF-TOKEN","csrf-fase0")
                            .contentType("application/json").content(comando.getValue()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("Acceso denegado")));
        }
        mvc.perform(delete("/api/empleados/500/rostro").session(sesion())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/empleados/500/rostro").session(sesion()).header("X-CSRF-TOKEN","csrf-fase0"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/empleados/rostros").session(sesion())).andExpect(status().isForbidden());
    }

    @Test void capturasBiometricasRespetanFormatoYCantidadMaxima() throws Exception {
        String png = "{\"paso\":\"FRENTE\",\"imagenBase64\":\"iVBORw0KGgo=\"}";
        String jpeg = "{\"paso\":\"FRENTE\",\"imagenBase64\":\"/9j/\"}";
        for (String capturas : List.of(png, String.join(",", Collections.nCopies(9, jpeg)))) {
            mvc.perform(post("/api/empleados/500/rostro").session(sesion()).header("X-CSRF-TOKEN","csrf-fase0")
                            .contentType("application/json")
                            .content("{\"consentimiento\":true,\"capturas\":[" + capturas + "]}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test void jsonDeEgresosConservaOrigenNulosFechaYEscala() throws Exception {
        when(egresos.listar(any(),eq(100))).thenReturn(List.of(new Egreso(9,100,LocalDate.of(2026,10,10),
                "Material","Compra F0",new BigDecimal("12.30"),8,null,true,null)));
        mvc.perform(get("/api/finanzas/egresos?idObra=100").session(sesion())).andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"idEgreso":9,"idObra":100,"fecha":"2026-10-10","tipoEgreso":"Material",
                        "concepto":"Compra F0","monto":12.30,"idCompra":8,"idCierre":null,"idPartida":null}]
                        """, JsonCompareMode.STRICT));
    }

    @Test void previewDePlanillaConservaRutaParametrosYCamposDelResumen() throws Exception {
        when(planillas.previsualizar(any(),eq(100),any(),any())).thenReturn(new GestionarPlanillaUseCase.ResumenPlanilla(
                100,"Obra F0",LocalDate.of(2026,10,1),LocalDate.of(2026,10,2),new BigDecimal("200.00"),List.of(
                new GestionarPlanillaUseCase.DetalleTrabajadorPlanilla(500,"Ana","12345678","Operario",2,
                        new BigDecimal("100.00"),new BigDecimal("200.00")))));
        mvc.perform(get("/api/finanzas/planillas/preview?idObra=100&desde=2026-10-01&hasta=2026-10-02").session(sesion()))
                .andExpect(status().isOk()).andExpect(content().json("""
                        {"idObra":100,"nombreObra":"Obra F0","desde":"2026-10-01","hasta":"2026-10-02",
                        "totalPlanilla":200.00,"trabajadores":[{"idEmpleado":500,"nombresApellidos":"Ana",
                        "dni":"12345678","cargo":"Operario","diasValidos":2,"jornalDiario":100.00,"subtotal":200.00}]}
                        """,JsonCompareMode.STRICT));
        verify(planillas).previsualizar(ACTOR,100,LocalDate.of(2026,10,1),LocalDate.of(2026,10,2));
    }

    @Test void paginaInicialPublicaElEstadoDeSesionYTokenCsrf() throws Exception {
        mvc.perform(get("/").session(sesion())).andExpect(status().isOk()).andExpect(view().name("index"))
                .andExpect(model().attribute("username","cont")).andExpect(model().attribute("rol","CONTADOR"))
                .andExpect(model().attribute("csrfToken","csrf-fase0"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/js/bootstrap.js?v=fase3")));
    }

    @Test void compraMultiItemMantiene201PayloadYDesvioAlMetodoCorrecto() throws Exception {
        Usuario usuario = new Usuario(); usuario.setIdUsuario(3); usuario.setUsername("alm");
        usuario.setRol("ALMACENERO"); usuario.setActivo(true);
        when(usuarios.findHabilitadoByLogin("alm")).thenReturn(Optional.of(usuario));
        UsuarioSesion actor = new UsuarioSesion(3,"alm","Almacen",RolSistema.ALMACENERO,false);
        MockHttpSession almacen = sesion(); almacen.setAttribute(SesionHttp.ATTR_USUARIO,actor);
        when(compras.registrarConItems(any(),eq(400),eq(100),eq("Factura"),eq("F0-1"),any(),anyList()))
                .thenReturn(new CompraMaterial(1,400,"Factura",LocalDate.of(2026,10,10),"F0-1",new BigDecimal("10.00"),true,null));
        mvc.perform(post("/api/compras").session(almacen).header("X-CSRF-TOKEN","csrf-fase0")
                        .contentType("application/json").content("""
                                {"idProveedor":400,"idObra":100,"tipoComprobante":"Factura","numeroComprobante":"F0-1",
                                "fechaCompra":"2026-10-10","items":[{"idMaterial":300,"cantidad":2,"precioUnitario":5}]}
                                """))
                .andExpect(status().isCreated()).andExpect(content().json("""
                        {"idCompra":1,"idProveedor":400,"tipoComprobante":"Factura","fechaCompra":"2026-10-10",
                        "numeroComprobante":"F0-1","total":10.00}
                        """,JsonCompareMode.STRICT));
        verify(compras).registrarConItems(eq(actor),eq(400),eq(100),eq("Factura"),eq("F0-1"),
                eq(LocalDate.of(2026,10,10)),argThat(items -> items.size()==1 && items.getFirst().idMaterial()==300));
    }

    @Test void capturaPublicaMantieneTokenEnRutaSinExigirSesionNiCsrf() throws Exception {
        Pago pago = new Pago(); pago.setIdPago(1); pago.setIdObra(100); pago.setIdValorizacion(700);
        pago.setIdComprobante(800); pago.setIdIngresoGenerado(2); pago.setMonto(new BigDecimal("118.00"));
        pago.setMetodoPago("PAYPAL_SANDBOX"); pago.setCodigoOperacion("EXT-F0"); pago.setPasarela("PAYPAL_SANDBOX");
        pago.setIdOrdenExterna("ORD-F0"); pago.setIdCapturaExterna("CAP-F0"); pago.setMontoCobro(new BigDecimal("31.47"));
        pago.setMonedaCobro("USD"); pago.setTipoCambio(new BigDecimal("3.7500")); pago.setMotivo("COMPLETED");
        pago.setFechaPago(LocalDateTime.of(2026,10,10,12,0)); pago.setEstado("APROBADO");
        when(externos.capturarPublico("codigo-f0","ORD-F0")).thenReturn(pago);
        mvc.perform(post("/api/public/pagos/codigo-f0/paypal/capturar").contentType("application/json")
                        .content("{\"idOrdenExterna\":\"ORD-F0\"}"))
                .andExpect(status().isOk()).andExpect(content().json("""
                        {"idPago":1,"idObra":100,"idValorizacion":700,"idComprobante":800,"idIngresoGenerado":2,
                        "monto":118.00,"metodoPago":"PAYPAL_SANDBOX","codigoOperacion":"EXT-F0","pasarela":"PAYPAL_SANDBOX",
                        "idOrdenExterna":"ORD-F0","idCapturaExterna":"CAP-F0","montoCobro":31.47,"monedaCobro":"USD",
                        "tipoCambio":3.7500,"marcaTarjeta":null,"ultimos4":null,"motivo":"COMPLETED",
                        "fechaPago":"2026-10-10T12:00:00","estado":"APROBADO"}
                        """,JsonCompareMode.STRICT));
        verify(externos).capturarPublico("codigo-f0","ORD-F0");
    }

    @Test void clienteConservaCamposJsonEnListadoYAlta() throws Exception {
        Cliente cliente=new Cliente(10,"RUC","20601234567","Cliente Referencia","952123456",null,"Lima",true,null);
        when(clientes.listar(ACTOR)).thenReturn(List.of(cliente));
        String json="""
                {"idCliente":10,"tipoDocumento":"RUC","numeroDocumento":"20601234567","nombreRazonSocial":"Cliente Referencia","telefono":"952123456","correo":null,"direccion":"Lima"}
                """;
        mvc.perform(get("/api/clientes").session(sesion())).andExpect(status().isOk())
                .andExpect(content().json("["+json+"]",JsonCompareMode.STRICT));
        var gerente=new UsuarioSesion(5,"ger","Gerente",RolSistema.GERENTE,false);
        var db=new Usuario();db.setIdUsuario(5);db.setUsername("ger");db.setRol("GERENTE");db.setActivo(true);
        when(usuarios.findHabilitadoByLogin("ger")).thenReturn(Optional.of(db));
        var session=sesion();session.setAttribute(SesionHttp.ATTR_USUARIO,gerente);
        when(clientes.guardar(eq(gerente),isNull(),eq("RUC"),eq("20601234567"),eq("Cliente Referencia"),eq("952123456"),isNull(),eq("Lima"))).thenReturn(cliente);
        mvc.perform(post("/api/clientes").session(session).header("X-CSRF-TOKEN","csrf-fase0").contentType("application/json")
                .content("""
                        {"tipoDocumento":"RUC","numeroDocumento":"20601234567","nombreRazonSocial":"Cliente Referencia","telefono":"952123456","direccion":"Lima"}
                        """))
                .andExpect(status().isCreated()).andExpect(content().json(json,JsonCompareMode.STRICT));
    }
    @Test void clienteIncompletoMantieneValidacionHttpSinEjecutarNegocio() throws Exception {
        mvc.perform(post("/api/clientes").session(sesion()).header("X-CSRF-TOKEN","csrf-fase0")
                .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(clientes);
    }

    @Test void cerrarPlanillaMantieneRuta201YContratoDeRespuesta() throws Exception {
        var desde=LocalDate.of(2026,10,1);var hasta=LocalDate.of(2026,10,2);
        var cierre=new CierrePlanilla(9,100,desde,hasta,LocalDateTime.of(2026,10,3,12,0),new BigDecimal("200.00"),4,true,null);
        when(planillas.cerrar(ACTOR,100,desde,hasta)).thenReturn(cierre);
        mvc.perform(post("/api/finanzas/planillas/cerrar").session(sesion()).header("X-CSRF-TOKEN","csrf-fase0")
                .contentType("application/json").content("""
                        {"idObra":100,"desde":"2026-10-01","hasta":"2026-10-02"}
                        """))
                .andExpect(status().isCreated()).andExpect(content().json("""
                        {"idCierre":9,"idObra":100,"fechaInicioPeriodo":"2026-10-01","fechaFinPeriodo":"2026-10-02","fechaCierre":"2026-10-03T12:00:00","montoTotal":200.00,"idUsuario":4}
                        """,JsonCompareMode.STRICT));
        verify(planillas).cerrar(ACTOR,100,desde,hasta);
    }


    private static final String TENTATIVA="4c925397-7484-4156-9aa1-c3c9e103eb47";
    private org.springframework.mock.web.MockMultipartFile datosResolucion(long version){
        String json="{\"versionEsperada\":"+version+",\"proveedor\":\"PROVEEDOR\",\"orden\":\"ORD-1\",\"captura\":\"CAP-1\",\"monto\":31.47,\"moneda\":\"USD\",\"resultado\":\"APROBADO\",\"referencia\":\"expediente-001\",\"huellaSha256\":\""+"0".repeat(64)+"\"}";
        return new org.springframework.mock.web.MockMultipartFile("resolucion","","application/json",json.getBytes(StandardCharsets.UTF_8));
    }
    private org.springframework.mock.web.MockMultipartFile documento(int size){
        return new org.springframework.mock.web.MockMultipartFile("documento","evidencia.txt","text/plain",new byte[size]);
    }
    @Test void pendientesDeCapturaExigenSesionYPermisoDeContador() throws Exception {
        mvc.perform(get("/api/pagos/capturas/pendientes")).andExpect(status().isUnauthorized());
        for(var rol:RolSistema.values())if(rol!=RolSistema.CONTADOR){
            var actor=new UsuarioSesion(4,"perfil",rol.name(),rol,false);
            var usuario=new Usuario();usuario.setIdUsuario(4);usuario.setUsername("perfil");usuario.setRol(rol.name());usuario.setActivo(true);
            when(usuarios.findHabilitadoByLogin("perfil")).thenReturn(Optional.of(usuario));
            var session=new MockHttpSession();session.setAttribute(SesionHttp.ATTR_USUARIO,actor);
            mvc.perform(get("/api/pagos/capturas/pendientes").session(session)).andExpect(status().isForbidden());
        }
        verifyNoInteractions(recuperacion);
        when(recuperacion.pendientes(ACTOR)).thenReturn(List.of());
        mvc.perform(get("/api/pagos/capturas/pendientes").session(sesion())).andExpect(status().isOk()).andExpect(content().json("[]"));
    }
    @Test void resolverCapturaRequiereCsrfYNoAceptaVersionODocumentoInvalidos() throws Exception {
        String ruta="/api/pagos/capturas/"+TENTATIVA+"/resolver";
        mvc.perform(multipart(ruta).file(datosResolucion(0)).file(documento(10)).session(sesion())).andExpect(status().isForbidden());
        mvc.perform(multipart(ruta).file(datosResolucion(-1)).file(documento(10)).session(sesion()).header("X-CSRF-TOKEN","csrf-fase0"))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart(ruta).file(datosResolucion(0)).file(documento(0)).session(sesion()).header("X-CSRF-TOKEN","csrf-fase0"))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart(ruta).file(datosResolucion(0)).file(documento(2*1024*1024+1)).session(sesion()).header("X-CSRF-TOKEN","csrf-fase0"))
                .andExpect(status().is(413));
        verifyNoInteractions(recuperacion);
    }
    @Test void resolucionHttpUsaElActorDeSesionYConservaEvidenciaYVersion() throws Exception {
        when(recuperacion.resolver(eq(ACTOR),eq(TENTATIVA),eq(0L),any())).thenReturn(
                new com.sigoc.sigoc_web.modules.cobranza.api.RecuperarCapturaUseCase.Resolucion(TENTATIVA,"CONSOLIDADA",2,9));
        mvc.perform(multipart("/api/pagos/capturas/"+TENTATIVA+"/resolver").file(datosResolucion(0)).file(documento(10))
                .session(sesion()).header("X-CSRF-TOKEN","csrf-fase0"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.idPago").value(9));
        var captor=org.mockito.ArgumentCaptor.forClass(com.sigoc.sigoc_web.modules.cobranza.api.RecuperarCapturaUseCase.Evidencia.class);
        verify(recuperacion).resolver(eq(ACTOR),eq(TENTATIVA),eq(0L),captor.capture());
        assertEquals("expediente-001",captor.getValue().referencia());assertEquals(10,captor.getValue().documentoProveedor().length);
    }

    private MockHttpSession sesion() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SesionHttp.ATTR_USUARIO,ACTOR);
        session.setAttribute(SesionHttp.ATTR_CSRF,"csrf-fase0");
        return session;
    }
    private SortedSet<String> referencia(String nombre) throws Exception {
        try (var in = getClass().getResourceAsStream("/fase0/"+nombre)) {
            assertNotNull(in,nombre);
            return new TreeSet<>(new String(in.readAllBytes(),StandardCharsets.UTF_8).lines().filter(s -> !s.isBlank()).toList());
        }
    }
}
