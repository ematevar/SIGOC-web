package com.sigoc.sigoc_web.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsolidacionPago;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.ConsultaEnlacePagable;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.GestionarCobranza;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.GestionarComprobante;
import com.sigoc.sigoc_web.modules.cobranza.application.usecases.IntentosPago;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Valorizacion;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ComprobantePort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PagoPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TipoCambioPort;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.ValorizacionPort;
import com.sigoc.sigoc_web.modules.obras.api.spi.ConsultaDependenciasObra;
import com.sigoc.sigoc_web.modules.obras.application.usecases.GestionarObra;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import com.sigoc.sigoc_web.fixtures.PuentesObrasPrueba;
import com.sigoc.sigoc_web.support.clientes.application.usecases.GestionarCliente;
import com.sigoc.sigoc_web.support.clientes.domain.models.Cliente;
import com.sigoc.sigoc_web.support.clientes.domain.ports.out.ClientePort;
import com.sigoc.sigoc_web.fixtures.PuentesClientesPrueba;

import com.sigoc.sigoc_web.fixtures.ObrasPrueba;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.domain.ports.out.*;
import com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters.ComprobantePdfAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** ADR-05: nombre al ultimo guardado, sin sincronizacion ni snapshot legal del PDF. */
class NombreClienteRegistradoTest {
    private final Clock clock=Clock.fixed(Instant.parse("2026-11-10T12:00:00Z"),ZoneOffset.UTC);
    private final UsuarioSesion gerente=new UsuarioSesion(5,"ger","Gerente",RolSistema.GERENTE,false);
    private final ObrasPrueba obras=mock(ObrasPrueba.class);
    private final ClientePort clientes=mock(ClientePort.class);
    private final ValorizacionPort vals=mock(ValorizacionPort.class);
    private final ComprobantePort comps=mock(ComprobantePort.class);
    private final PagoPort pagos=mock(PagoPort.class);
    private Obra obra;
    private Cliente cliente;
    private Comprobante comp;
    @BeforeEach void datos(){
        obra=new Obra(1,2,"Puente","Nombre registrado","Lima",new BigDecimal("1000.00"),
                LocalDate.of(2026,1,1),LocalDate.of(2026,12,31),"En Ejecución",true,null);
        cliente=new Cliente(2,"RUC","20601234567","Nombre registrado","952123456",null,null,true,null);
        var val=new Valorizacion();val.setIdValorizacion(3);val.setIdObra(1);val.setNumero(1);val.setPeriodo("2026-10");
        comp=new Comprobante(4,3,"CV01","CV01-000001",LocalDate.of(2026,11,1),
                new BigDecimal("100.00"),new BigDecimal("18.00"),new BigDecimal("118.00"),"EMITIDO",true,null);
        comp.setCodigoPago("codigo");comp.setVenceEl(LocalDateTime.now(clock).plusDays(1));
        when(obras.findById(1)).thenReturn(Optional.of(obra));when(obras.findByIdParaActualizar(1)).thenReturn(Optional.of(obra));
        when(obras.guardar(any())).thenAnswer(i->i.getArgument(0));
        when(clientes.findById(2)).thenReturn(Optional.of(cliente));when(clientes.guardar(any())).thenAnswer(i->i.getArgument(0));
        when(vals.findById(3)).thenReturn(Optional.of(val));
        when(comps.findByCodigoPago("codigo")).thenReturn(Optional.of(comp));
    }
    private void renombrar(){new GestionarCliente(clientes).guardar(gerente,2,"RUC","20601234567","Cliente vigente",
            "952123456",null,null);}
    private String publico(){
        var intentos=new IntentosPago(pagos,clock,72);
        return new GestionarCobranza(pagos,PuentesObrasPrueba.lectura(obras),vals,comps,PuentesClientesPrueba.consulta(clientes),mock(TipoCambioPort.class),null,clock,
                new ConsultaEnlacePagable(comps,vals,PuentesObrasPrueba.lectura(obras),clock,intentos),intentos,mock(ConsolidacionPago.class))
                .consultarEnlacePublico("codigo").clienteNombre();
    }
    private String pdf() throws Exception {
        var resultado=new GestionarComprobante(comps,vals,PuentesObrasPrueba.lectura(obras),PuentesClientesPrueba.consulta(clientes),new ComprobantePdfAdapter(),clock,72)
                .generarPdfPublico("codigo");
        try(var reader=new PdfReader(resultado.contenido())){
            var extractor=new PdfTextExtractor(reader);var texto=new StringBuilder();
            for(int i=1;i<=reader.getNumberOfPages();i++)texto.append(extractor.getTextFromPage(i));
            return texto.toString();
        }
    }
    @Test void renombrarSinGuardarObraNoSincronizaNombrePeroPresentaClienteActual() throws Exception {
        renombrar();
        assertEquals("Nombre registrado",obra.getCliente());verify(obras,never()).guardar(any());
        assertEquals("Cliente vigente",publico());
        String texto=pdf();assertTrue(texto.contains("Cliente vigente"));assertFalse(texto.contains("Nombre registrado"));
        assertTrue(texto.contains("Cliente:"));assertFalse(texto.contains("ClienteVista:"));
    }
    @Test void guardarObraActualizaNombreDesdeElClienteVinculado(){
        renombrar();
        var guardada=new GestionarObra(obras,PuentesClientesPrueba.consulta(clientes),mock(ConsultaDependenciasObra.class))
                .guardar(gerente,1,2,"Puente","Texto ignorado","Lima",new BigDecimal("1000"),
                        obra.getFechaInicioPlan(),obra.getFechaFinPlan(),obra.getEstado());
        assertEquals("Cliente vigente",guardada.getCliente());assertEquals(2,guardada.getIdCliente());
    }
    @Test void obraSinVinculoGuardaTextoYLoUsaEnPublicoYPdf() throws Exception {
        new GestionarObra(obras,PuentesClientesPrueba.consulta(clientes),mock(ConsultaDependenciasObra.class))
                .guardar(gerente,1,null,"Puente","  Cliente libre  ","Lima",new BigDecimal("1000"),
                        obra.getFechaInicioPlan(),obra.getFechaFinPlan(),obra.getEstado());
        assertNull(obra.getIdCliente());assertEquals("Cliente libre",obra.getCliente());
        assertEquals("Cliente libre",publico());assertTrue(pdf().contains("Cliente libre"));
        verify(clientes,never()).findById(anyInt());
    }
    @Test void vinculoAusenteEnCatalogoCaeAlNombreRegistrado() throws Exception {
        when(clientes.findById(2)).thenReturn(Optional.empty());
        assertEquals("Nombre registrado",publico());assertTrue(pdf().contains("Nombre registrado"));
    }
    @Test void sinNombreNiClienteConservaPlaceholdersActuales() throws Exception {
        obra.setIdCliente(null);obra.setCliente(null);
        assertEquals("-",publico());assertTrue(pdf().contains("No especificado"));
    }
}
