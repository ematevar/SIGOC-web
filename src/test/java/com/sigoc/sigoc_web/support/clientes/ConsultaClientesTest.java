package com.sigoc.sigoc_web.support.clientes;
import com.sigoc.sigoc_web.support.clientes.application.ConsultaClientes;
import com.sigoc.sigoc_web.support.clientes.domain.models.Cliente;
import com.sigoc.sigoc_web.support.clientes.domain.ports.out.ClientePort;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ConsultaClientesTest {
    @Test void proyeccionEsInmutableYLaSiguienteConsultaReflejaNombreVigente() {
        var puerto=mock(ClientePort.class);var cliente=new Cliente(2,"RUC","20601234567","Anterior",null,null,null,true,null);
        when(puerto.findById(2)).thenReturn(Optional.of(cliente));
        var consulta=new ConsultaClientes(puerto);var previo=consulta.findById(2).orElseThrow();
        cliente.setNombreRazonSocial("Actual");
        assertEquals("Anterior",previo.nombreRazonSocial());
        assertEquals("Actual",consulta.findById(2).orElseThrow().nombreRazonSocial());
        assertTrue(previo.getClass().isRecord());
    }
    @Test void consultaConservaAusenciaYEstadoInactivoParaElLlamador() {
        var puerto=mock(ClientePort.class);var consulta=new ConsultaClientes(puerto);
        assertTrue(consulta.findById(8).isEmpty());
        when(puerto.findById(2)).thenReturn(Optional.of(new Cliente(2,"DNI","74859612","Ana",null,null,null,false,null)));
        assertFalse(consulta.findById(2).orElseThrow().isActivo());
    }
}
