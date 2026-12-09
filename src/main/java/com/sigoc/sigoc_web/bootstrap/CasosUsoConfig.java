package com.sigoc.sigoc_web.bootstrap;
import com.sigoc.sigoc_web.read.reportes.api.GenerarReporteUseCase;
import com.sigoc.sigoc_web.read.reportes.application.usecases.GestionarReporte;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ExportadorReportePort;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ReporteQueryPort;
import com.sigoc.sigoc_web.modules.cobranza.api.RecuperarCapturaUseCase;
import com.sigoc.sigoc_web.modules.cobranza.api.spi.ConsultaIntegridadPagoPort;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.AplicarResultadoCaptura;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsolidacionPago;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsultaEnlacePagable;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.GestionarCobranza;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.GestionarComprobante;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.GestionarTipoCambio;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.GestionarValorizacion;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.IntentosPago;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ProcesarPagoExterno;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ProcesarPagoTarjeta;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.RecuperarCaptura;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.GestionarCobranzaUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.GestionarComprobanteUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.GestionarTipoCambioUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.GestionarValorizacionUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoExternoUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.in.ProcesarPagoTarjetaUseCase;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ExportadorComprobantePdfPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaTarjetaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TentativaCapturaPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TipoCambioPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TransaccionPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ValorizacionPort;
import com.sigoc.sigoc_web.modules.personal.application.usecases.EnrolarRostro;
import com.sigoc.sigoc_web.modules.personal.application.usecases.MarcarAsistenciaFacial;
import com.sigoc.sigoc_web.modules.personal.domain.models.UmbralesBiometricos;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.EnrolarRostroUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.MarcarAsistenciaFacialUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.MotorReconocimientoFacialPort;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.PlantillaFacialPort;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.RetoVidaPort;
import com.sigoc.sigoc_web.modules.personal.application.usecases.GestionarAsistencia;
import com.sigoc.sigoc_web.modules.personal.application.usecases.GestionarEmpleado;
import com.sigoc.sigoc_web.modules.personal.application.usecases.GestionarPlanilla;
import com.sigoc.sigoc_web.modules.personal.application.usecases.GestionarProduccion;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarAsistenciaUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarEmpleadoUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarPlanillaUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.GestionarProduccionUseCase;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.AsistenciaPort;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.CierrePlanillaPort;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.EmpleadoPort;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.ProduccionPort;
import com.sigoc.sigoc_web.modules.abastecimiento.application.usecases.GestionarCompra;
import com.sigoc.sigoc_web.modules.abastecimiento.application.usecases.GestionarConsumo;
import com.sigoc.sigoc_web.modules.abastecimiento.application.usecases.GestionarMaterial;
import com.sigoc.sigoc_web.modules.abastecimiento.application.usecases.GestionarProveedor;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.GestionarCompraUseCase;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.GestionarConsumoUseCase;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.GestionarMaterialUseCase;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.GestionarProveedorUseCase;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CatalogoMaterialPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CompraPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.ConsumoPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.ProveedorPort;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.StockMaterialPort;
import com.sigoc.sigoc_web.modules.finanzas.api.RegistroFinancieroPorOrigen;
import com.sigoc.sigoc_web.modules.finanzas.application.usecases.GestionarEgreso;
import com.sigoc.sigoc_web.modules.finanzas.application.usecases.GestionarIngreso;
import com.sigoc.sigoc_web.modules.finanzas.application.usecases.RegistrarFinanzasPorOrigen;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.in.GestionarEgresoUseCase;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.in.GestionarIngresoUseCase;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.EgresoPort;
import com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.IngresoPort;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaDependenciasObra;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaDependenciasPartida;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaMaterialPresupuestable;
import com.sigoc.sigoc_web.modules.obras.application.usecases.GestionarAvance;
import com.sigoc.sigoc_web.modules.obras.application.usecases.GestionarDependencia;
import com.sigoc.sigoc_web.modules.obras.application.usecases.GestionarObra;
import com.sigoc.sigoc_web.modules.obras.application.usecases.GestionarPartida;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarAvanceUseCase;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarDependenciaUseCase;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarObraUseCase;
import com.sigoc.sigoc_web.modules.obras.domain.ports.in.GestionarPartidaUseCase;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AdministracionObraPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AvancePartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.BloqueoObraPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.ConsultaObraPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.DependenciaPartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaMaterialPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.modules.obras.api.*;
import com.sigoc.sigoc_web.modules.obras.application.ConsultasObras;
import com.sigoc.sigoc_web.modules.identidad.api.AutenticarUsuarioUseCase;
import com.sigoc.sigoc_web.modules.identidad.api.CambiarClaveUseCase;
import com.sigoc.sigoc_web.modules.identidad.application.usecases.AutenticarUsuario;
import com.sigoc.sigoc_web.modules.identidad.application.usecases.CambiarClave;
import com.sigoc.sigoc_web.modules.identidad.application.usecases.GestionarUsuario;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.in.GestionarUsuarioUseCase;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.AdministracionUsuariosPort;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.ConsultaUsuarioSesionPort;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.CredencialesUsuarioPort;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.IntentosLoginPort;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.PasswordHasherPort;
import com.sigoc.sigoc_web.modules.identidad.domain.ports.out.RolPort;
import com.sigoc.sigoc_web.support.clientes.application.usecases.GestionarCliente;
import com.sigoc.sigoc_web.support.clientes.domain.ports.in.GestionarClienteUseCase;
import com.sigoc.sigoc_web.support.clientes.domain.ports.out.ClientePort;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import com.sigoc.sigoc_web.support.auditoria.application.usecases.ConsultarAuditoria;
import com.sigoc.sigoc_web.support.auditoria.domain.ports.in.ConsultarAuditoriaUseCase;
import com.sigoc.sigoc_web.modules.finanzas.infrastructure.config.RegistroFinancieroEnTransaccion;

import com.sigoc.sigoc_web.support.clientes.api.ConsultaClientesApi;
import com.sigoc.sigoc_web.support.clientes.application.ConsultaClientes;
import com.sigoc.sigoc_web.shared.kernel.exceptions.MarcacionFacialRechazadaException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.PagoRechazadoException;
import com.sigoc.sigoc_web.modules.identidad.domain.services.CaptchaService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Cableado de los 25 puertos de entrada (CU-01 a CU-25) con límites transaccionales
 * aplicados en la frontera de infraestructura para mantener domain y application
 * libres de dependencias de Spring/Jakarta.
 */
@Configuration
@org.springframework.scheduling.annotation.EnableScheduling
public class CasosUsoConfig {
    /** Sin proxy transaccional: llama a servicios externos y cada consulta abre su propia lectura. */
    @Bean
    public com.sigoc.sigoc_web.read.reportes.api.GenerarReporteInteligenteUseCase generarReporteInteligenteUseCase(
            com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosAnaliticaPort datos,
            com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort modelos,
            com.sigoc.sigoc_web.read.reportes.domain.ports.out.ClimaPort clima,
            ExportadorReportePort exportador, Clock clock){
        return new com.sigoc.sigoc_web.read.reportes.application.usecases.GestionarReporteInteligente(datos,modelos,clima,exportador,clock);
    }

    @Bean
    public com.sigoc.sigoc_web.support.notificaciones.api.VinculoAvisosUseCase vinculoAvisosUseCase(
            com.sigoc.sigoc_web.support.notificaciones.domain.ports.out.MensajeriaPort mensajeria){
        return new com.sigoc.sigoc_web.support.notificaciones.application.GestionarVinculoAvisos(mensajeria);
    }

    @Bean
    public com.sigoc.sigoc_web.support.notificaciones.api.AvisosOperativosUseCase avisosOperativosUseCase(
            com.sigoc.sigoc_web.support.notificaciones.domain.ports.out.MensajeriaPort mensajeria,
            com.sigoc.sigoc_web.modules.identidad.domain.ports.out.AdministracionUsuariosPort usuarios,
            com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CatalogoMaterialPort materiales,
            com.sigoc.sigoc_web.modules.obras.domain.ports.out.AdministracionObraPort obras,
            Clock clock){
        com.sigoc.sigoc_web.modules.identidad.api.ConsultaDestinatariosApi destinatarios=roles->usuarios.findAll().stream()
                .filter(u->u.isActivo() && !u.isRequiereCambioClave()
                        && com.sigoc.sigoc_web.domain.models.RolSistema.desde(u.getRol()).filter(roles::contains).isPresent())
                .map(u->u.getIdUsuario()).toList();
        com.sigoc.sigoc_web.modules.abastecimiento.api.ConsultaAlertasStockApi stock=()->materiales.findAlertasStockMinimo().stream()
                .map(m->new com.sigoc.sigoc_web.modules.abastecimiento.api.ConsultaAlertasStockApi.AlertaStock(
                        m.getIdMaterial(),m.getNombre(),m.getStockActual(),m.getStockMinimo(),m.getUnidadMedida())).toList();
        com.sigoc.sigoc_web.modules.obras.api.ConsultaObrasActivasApi activas=()->obras.findAllActivas().stream()
                .map(x->new com.sigoc.sigoc_web.modules.obras.api.ObraVista(x.getIdObra(),x.getIdCliente(),x.getNombre(),x.getCliente(),
                        x.getPresupuestoTotal(),x.getFechaInicioPlan(),x.getFechaFinPlan(),x.getEstado(),x.isActivo(),x.isOperable())).toList();
        return new com.sigoc.sigoc_web.support.notificaciones.application.EmitirAvisosOperativos(mensajeria,destinatarios,stock,activas,clock);
    }

    @Bean
    public ConsultaAvanceValorizableApi consultaAvanceValorizable(PartidaPort partidas,AvancePartidaPort avances){return new com.sigoc.sigoc_web.modules.obras.application.ConsultaAvanceValorizable(partidas,avances);}

    @Bean
    public ConsultasObras consultasObras(BloqueoObraPort obras, PartidaPort partidas){return new ConsultasObras(obras,partidas);}

    @Bean
    public com.sigoc.sigoc_web.support.clientes.api.ClientesAdministracionApi clientesAdministracionApi(GestionarClienteUseCase administrar){
        return new com.sigoc.sigoc_web.support.clientes.application.AdministracionClientes(administrar);
    }


    @Bean
    public ConsultaClientesApi consultaClientesApi(ClientePort clientes){return new ConsultaClientes(clientes);}

    @Bean
    public RecuperarCapturaUseCase recuperarCapturaUseCase(TentativaCapturaPort tentativas,ComprobantePort comprobantes,
            TransaccionPort transacciones,AplicarResultadoCaptura aplicador){
        return new RecuperarCaptura(tentativas,comprobantes,transacciones,aplicador);
    }

    @Bean
    public AplicarResultadoCaptura aplicarResultadoCaptura(TentativaCapturaPort tentativas,PagoPort pagos,
            ComprobantePort comprobantes,ValorizacionPort valorizaciones,ConsultaObrasApi obras,
            ConsultaIntegridadPagoPort integridad,ConsolidacionPago consolidacion,IntentosPago intentos,
            AuditoriaEventoPort auditoria,Clock clock){
        return new AplicarResultadoCaptura(tentativas,pagos,comprobantes,valorizaciones,obras,integridad,consolidacion,intentos,auditoria,clock);
    }

    @Bean
    public org.springframework.boot.ApplicationRunner verificarEsquemaCapturas(TentativaCapturaPort tentativas,
            org.springframework.core.env.Environment entorno){
        return argumentos->{
            if(entorno.containsProperty("sigoc.pago.modo-captura"))
                throw new IllegalStateException("La seleccion de modos de captura fue retirada; usa sigoc.pago.capturas-habilitadas.");
            tentativas.verificarEsquema();
        };
    }

    @Bean
    public ConsolidacionPago consolidacionPago(PagoPort pagos,RegistroFinancieroPorOrigen registro,
            ComprobantePort comprobantes,ValorizacionPort valorizaciones,Clock clock,
            com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.AvisoPagoPort aviso){
        return new ConsolidacionPago(pagos,registro,comprobantes,valorizaciones,clock,aviso);
    }

    @Bean
    public IntentosPago intentosPago(PagoPort pagos, Clock clock,
            com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.OrigenIntentoPagoPort origen,
            @Value("${sigoc.pago.enlace-horas-vigencia:72}") int horas){
        return new IntentosPago(pagos, clock, horas, origen);
    }

    @Bean
    public ConsultaEnlacePagable consultaEnlacePagable(ComprobantePort comprobantes, ValorizacionPort valorizaciones, ConsultaObrasApi obras, Clock clock, IntentosPago intentos){
        return new ConsultaEnlacePagable(comprobantes, valorizaciones, obras, clock, intentos);
    }

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("America/Lima"));
    }

    @Bean
    public CaptchaService captchaService() {
        return new CaptchaService();
    }

    // ---------- Seguridad, Usuarios y Auditoría (CU-01, CU-02, CU-23, CU-25) ----------

    @Bean
    public AutenticarUsuarioUseCase autenticarUsuarioUseCase(ConsultaUsuarioSesionPort usuarioPort, PasswordHasherPort hasher,
                                                             IntentosLoginPort intentos, CaptchaService captcha,
                                                             Clock clock, AuditoriaEventoPort auditoriaPort,
                                                             PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(AutenticarUsuarioUseCase.class,
                new AutenticarUsuario(usuarioPort, hasher, intentos, captcha, clock, auditoriaPort), txManager);
    }

    @Bean
    public CambiarClaveUseCase cambiarClaveUseCase(CredencialesUsuarioPort usuarioPort, PasswordHasherPort hasher,
                                                   AuditoriaEventoPort auditoriaPort, Clock clock,
                                                   PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(CambiarClaveUseCase.class,
                new CambiarClave(usuarioPort, hasher, auditoriaPort, clock), txManager);
    }

    @Bean
    public GestionarUsuarioUseCase gestionarUsuarioUseCase(AdministracionUsuariosPort usuarioPort, RolPort rolPort,
                                                           PasswordHasherPort hasher, AuditoriaEventoPort auditoriaPort,
                                                           Clock clock, PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarUsuarioUseCase.class,
                new GestionarUsuario(usuarioPort, rolPort, hasher, auditoriaPort, clock), txManager);
    }

    @Bean
    public ConsultarAuditoriaUseCase consultarAuditoriaUseCase(AuditoriaEventoPort auditoriaPort,
                                                               PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(ConsultarAuditoriaUseCase.class,
                new ConsultarAuditoria(auditoriaPort), txManager);
    }

    // ---------- Clientes, Obras, Partidas y Avances (CU-03, CU-04, CU-05, CU-17) ----------

    @Bean
    public GestionarClienteUseCase gestionarClienteUseCase(ClientePort clientePort,
                                                           PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarClienteUseCase.class,
                new GestionarCliente(clientePort), txManager);
    }

    @Bean
    public GestionarObraUseCase gestionarObraUseCase(AdministracionObraPort obraPort, ConsultaClientesApi clientePort, ConsultaDependenciasObra dependencias,
                                                     AuditoriaEventoPort auditoriaPort, Clock clock, PartidaPort partidaPort,
                                                     PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarObraUseCase.class,
                new GestionarObra(obraPort, clientePort, dependencias, auditoriaPort, clock, partidaPort), txManager);
    }

    @Bean
    public GestionarPartidaUseCase gestionarPartidaUseCase(PartidaPort partidaPort, BloqueoObraPort obraPort,
                                                           PartidaMaterialPort partidaMaterialPort, ConsultaDependenciasPartida dependencias, ConsultaMaterialPresupuestable materialPresupuestable,
                                                           DependenciaPartidaPort dependenciaPort,
                                                           AuditoriaEventoPort auditoriaPort, Clock clock,
                                                           PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarPartidaUseCase.class,
                new GestionarPartida(partidaPort, obraPort, partidaMaterialPort, dependencias, materialPresupuestable, dependenciaPort, auditoriaPort, clock), txManager);
    }

    @Bean
    public GestionarDependenciaUseCase gestionarDependenciaUseCase(DependenciaPartidaPort dependenciaPort,
                                                                   PartidaPort partidaPort,
                                                                   BloqueoObraPort obraPort,
                                                                   AuditoriaEventoPort auditoriaPort,
                                                                   Clock clock,
                                                                   PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarDependenciaUseCase.class,
                new GestionarDependencia(dependenciaPort, partidaPort, obraPort, auditoriaPort, clock), txManager);
    }

    @Bean
    public GestionarAvanceUseCase gestionarAvanceUseCase(AvancePartidaPort avancePort, PartidaPort partidaPort,
                                                         BloqueoObraPort obraPort, DependenciaPartidaPort dependenciaPort, Clock clock,
                                                         PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarAvanceUseCase.class,
                new GestionarAvance(avancePort, partidaPort, obraPort, dependenciaPort, clock), txManager);
    }

    // ---------- Logística: Materiales, Compras, Consumos y Proveedores (CU-06..CU-09) ----------

    @Bean
    public GestionarMaterialUseCase gestionarMaterialUseCase(CatalogoMaterialPort materialPort,
                                                             PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarMaterialUseCase.class,
                new GestionarMaterial(materialPort), txManager);
    }

    @Bean
    public GestionarCompraUseCase gestionarCompraUseCase(CompraPort compraPort, ProveedorPort proveedorPort,
                                                         ConsultaObrasApi obraPort, StockMaterialPort materialPort,
                                                         RegistroFinancieroPorOrigen registroFinanciero, Clock clock,
                                                         PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarCompraUseCase.class,
                new GestionarCompra(compraPort, proveedorPort, obraPort, materialPort, registroFinanciero, clock), txManager);
    }

    /** Sin proxy transaccional: la llamada a la IA no debe retener una transacción. */
    @Bean
    public com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.LeerFacturaUseCase leerFacturaUseCase(
            com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.LectorFacturaPort lector, ProveedorPort proveedorPort,
            com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CatalogoMaterialPort catalogo) {
        return new com.sigoc.sigoc_web.modules.abastecimiento.application.usecases.LeerFacturaCompra(lector, proveedorPort, catalogo);
    }

    @Bean
    public GestionarConsumoUseCase gestionarConsumoUseCase(ConsumoPort consumoPort, StockMaterialPort materialPort,
                                                           ConsultaPartidasApi partidaPort, ConsultaObrasApi obraPort, Clock clock,
                                                           com.sigoc.sigoc_web.modules.abastecimiento.api.spi.ConsultaPresupuestoConsumo presupuesto,
            com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.AutorizacionConsumoPort autorizaciones,
            AuditoriaEventoPort auditoria,
            PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarConsumoUseCase.class,
                new GestionarConsumo(consumoPort, materialPort, partidaPort, obraPort, clock, presupuesto, autorizaciones, auditoria), txManager);
    }

    @Bean
    public GestionarProveedorUseCase gestionarProveedorUseCase(ProveedorPort proveedorPort,
                                                               PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarProveedorUseCase.class,
                new GestionarProveedor(proveedorPort), txManager);
    }

    // ---------- Personal, Asistencia y Producción (CU-10..CU-12) ----------

    @Bean
    public GestionarEmpleadoUseCase gestionarEmpleadoUseCase(EmpleadoPort empleadoPort,
                                                             PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarEmpleadoUseCase.class,
                new GestionarEmpleado(empleadoPort), txManager);
    }

    @Bean
    public GestionarAsistenciaUseCase gestionarAsistenciaUseCase(AsistenciaPort asistenciaPort,
                                                                 EmpleadoPort empleadoPort, BloqueoObrasApi obraPort,
                                                                 Clock clock, PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarAsistenciaUseCase.class,
                new GestionarAsistencia(asistenciaPort, empleadoPort, obraPort, clock), txManager);
    }

    @Bean
    public com.sigoc.sigoc_web.modules.personal.domain.ports.in.TerminalAsistenciaUseCase terminalAsistenciaUseCase(
            ConsultaObrasApi obras, AuditoriaEventoPort auditoria, Clock clock, PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(com.sigoc.sigoc_web.modules.personal.domain.ports.in.TerminalAsistenciaUseCase.class,
                new com.sigoc.sigoc_web.modules.personal.application.usecases.AutorizarTerminalAsistencia(obras,auditoria,clock),txManager);
    }

    @Bean
    public UmbralesBiometricos umbralesBiometricos() {
        return UmbralesBiometricos.porDefecto();
    }

    @Bean
    public EnrolarRostroUseCase enrolarRostroUseCase(PlantillaFacialPort plantillaPort, EmpleadoPort empleadoPort,
                                                     MotorReconocimientoFacialPort motor,
                                                     AuditoriaEventoPort auditoriaPort, Clock clock,
                                                     UmbralesBiometricos umbrales,
                                                     PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(EnrolarRostroUseCase.class,
                new EnrolarRostro(plantillaPort, empleadoPort, motor, auditoriaPort, clock, umbrales), txManager);
    }

    @Bean
    public MarcarAsistenciaFacialUseCase marcarAsistenciaFacialUseCase(PlantillaFacialPort plantillaPort,
            EmpleadoPort empleadoPort, AsistenciaPort asistenciaPort, BloqueoObrasApi obraPort,
            MotorReconocimientoFacialPort motor, RetoVidaPort retoPort, AuditoriaEventoPort auditoriaPort,
            Clock clock, UmbralesBiometricos umbrales, PlatformTransactionManager txManager) {
        // El rechazo se confirma para no perder el evento de auditoría.
        return TransaccionalProxy.envolver(MarcarAsistenciaFacialUseCase.class,
                new MarcarAsistenciaFacial(plantillaPort, empleadoPort, asistenciaPort, obraPort, motor, retoPort,
                        auditoriaPort, clock, umbrales),
                txManager, MarcacionFacialRechazadaException.class);
    }

    @Bean
    public GestionarProduccionUseCase gestionarProduccionUseCase(ProduccionPort produccionPort,
                                                                 EmpleadoPort empleadoPort, ConsultaPartidasApi partidaPort,
                                                                 ConsultaObrasApi obraPort, AsistenciaPort asistenciaPort,
                                                                 Clock clock, PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarProduccionUseCase.class,
                new GestionarProduccion(produccionPort, empleadoPort, partidaPort, obraPort, asistenciaPort, clock),
                txManager);
    }

    @Bean
    public RegistroFinancieroPorOrigen registroFinancieroPorOrigen(IngresoPort ingresos,EgresoPort egresos){
        return new RegistroFinancieroEnTransaccion(new RegistrarFinanzasPorOrigen(ingresos,egresos));
    }

    // ---------- Finanzas, Planillas y Reportes (CU-13..CU-16) ----------

    @Bean
    public GestionarIngresoUseCase gestionarIngresoUseCase(IngresoPort ingresoPort, ConsultaObrasApi obraPort,
                                                           Clock clock, PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarIngresoUseCase.class,
                new GestionarIngreso(ingresoPort, obraPort, clock), txManager);
    }

    @Bean
    public GestionarPlanillaUseCase gestionarPlanillaUseCase(CierrePlanillaPort cierrePort, BloqueoObrasApi obraPort,
                                                             AsistenciaPort asistenciaPort, EmpleadoPort empleadoPort,
                                                             RegistroFinancieroPorOrigen registroFinanciero, Clock clock,
                                                             AuditoriaEventoPort auditoriaPort,
                                                             PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarPlanillaUseCase.class,
                new GestionarPlanilla(cierrePort, obraPort, asistenciaPort, empleadoPort, registroFinanciero, clock, auditoriaPort),
                txManager);
    }

    @Bean
    public GestionarEgresoUseCase gestionarEgresoUseCase(EgresoPort egresoPort, BloqueoObrasApi obraPort,
                                                         Clock clock, com.sigoc.sigoc_web.modules.finanzas.domain.ports.out.ImputacionEgresoPort imputaciones,
            ConsultaPartidasApi partidas, AuditoriaEventoPort auditoria,
            PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarEgresoUseCase.class,
                new GestionarEgreso(egresoPort, obraPort, clock, imputaciones, partidas, auditoria), txManager);
    }

    @Bean
    public GenerarReporteUseCase generarReporteUseCase(ReporteQueryPort reporteQueryPort,
                                                       ExportadorReportePort exportadorPort,
                                                       com.sigoc.sigoc_web.read.reportes.domain.ports.out.ControlGerencialQueryPort control, Clock clock,
            @org.springframework.beans.factory.annotation.Value("${sigoc.reportes.factor-carga-social:2.10}") java.math.BigDecimal factorCargaSocial,
            PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GenerarReporteUseCase.class,
                new GestionarReporte(reporteQueryPort, exportadorPort, control, clock, factorCargaSocial), txManager);
    }

    // ---------- Valorizaciones, Comprobantes, Tipo de Cambio y Pagos (CU-18..CU-22, CU-24) ----------

    @Bean
    public GestionarValorizacionUseCase gestionarValorizacionUseCase(ValorizacionPort valorizacionPort,
                                                                     BloqueoObrasApi obraPort,
                                                                     ConsultaAvanceValorizableApi avancePartidaPort, Clock clock,
                                                                     PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarValorizacionUseCase.class,
                new GestionarValorizacion(valorizacionPort, obraPort, avancePartidaPort, clock),
                txManager);
    }

    @Bean
    public GestionarComprobanteUseCase gestionarComprobanteUseCase(ComprobantePort comprobantePort,
                                                                   ValorizacionPort valorizacionPort,
                                                                   ConsultaObrasApi obraPort, ConsultaClientesApi clientePort,
                                                                   ExportadorComprobantePdfPort pdfPort, Clock clock,
                                                                   @Value("${sigoc.pago.enlace-horas-vigencia:72}") int horasVigencia,
                                                                   PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarComprobanteUseCase.class,
                new GestionarComprobante(comprobantePort, valorizacionPort, obraPort, clientePort, pdfPort, clock, horasVigencia),
                txManager);
    }

    @Bean
    public GestionarTipoCambioUseCase gestionarTipoCambioUseCase(TipoCambioPort tipoCambioPort, Clock clock,
                                                                 AuditoriaEventoPort auditoriaPort,
                                                                 PlatformTransactionManager txManager) {
        return TransaccionalProxy.envolver(GestionarTipoCambioUseCase.class,
                new GestionarTipoCambio(tipoCambioPort, clock, auditoriaPort), txManager);
    }

    @Bean
    public GestionarCobranzaUseCase gestionarCobranzaUseCase(PagoPort pagoPort, ConsultaObrasApi obraPort, ValorizacionPort valorizacionPort, ComprobantePort comprobantePort, ConsultaClientesApi clientePort, TipoCambioPort tipoCambioPort, PasarelaPagoExternaPort pasarelaExternaPort, Clock clock, AuditoriaEventoPort auditoriaPort, PlatformTransactionManager txManager, ConsultaEnlacePagable enlaces, IntentosPago intentos, ConsolidacionPago consolidacion) {
        return TransaccionalProxy.envolver(GestionarCobranzaUseCase.class,
                new GestionarCobranza(pagoPort, obraPort, valorizacionPort, comprobantePort, clientePort, tipoCambioPort, pasarelaExternaPort, clock, auditoriaPort, enlaces, intentos, consolidacion),
                txManager, PagoRechazadoException.class);
    }

    @Bean
    public ProcesarPagoExternoUseCase procesarPagoExternoUseCase(ComprobantePort comprobantes,
            TipoCambioPort cotizaciones,PasarelaPagoExternaPort pasarela,TransaccionPort transacciones,
            Clock clock,ConsultaEnlacePagable enlaces,IntentosPago intentos,
            TentativaCapturaPort tentativas,AplicarResultadoCaptura aplicador,
            @Value("${sigoc.pago.capturas-habilitadas:true}") boolean habilitadas) {
        // Una sola implementacion: reserva durable, HTTP fuera de TX y consolidacion atomica.
        return new ProcesarPagoExterno(enlaces,comprobantes,cotizaciones,pasarela,tentativas,
                transacciones,aplicador,intentos,clock,habilitadas);
    }

    @Bean
    public ProcesarPagoTarjetaUseCase procesarPagoTarjetaUseCase(PasarelaTarjetaPort pasarelaTarjetaPort, Clock clock, AuditoriaEventoPort auditoriaPort, PlatformTransactionManager txManager, ConsultaEnlacePagable enlaces, IntentosPago intentos, ConsolidacionPago consolidacion) {
        return TransaccionalProxy.envolver(ProcesarPagoTarjetaUseCase.class,
                new ProcesarPagoTarjeta(pasarelaTarjetaPort, clock, auditoriaPort, enlaces, intentos, consolidacion),
                txManager, PagoRechazadoException.class);
    }
}
