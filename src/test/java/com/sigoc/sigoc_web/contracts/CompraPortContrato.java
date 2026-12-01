package com.sigoc.sigoc_web.contracts;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.CompraMaterial;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.DetalleCompra;
import com.sigoc.sigoc_web.domain.models.*;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.CompraPort;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
/** Mismo contrato ejecutable para doble en memoria y adaptador JPA real. */
public interface CompraPortContrato {
    CompraPort compras();
    int numeroDetalles();
    default CompraMaterial cabecera() {
        return new CompraMaterial(null,400,"Factura",LocalDate.now().minusDays(2),"CONTRATO-1",new BigDecimal("25.00"),true,null);
    }
    default DetalleCompra detalle(int material, String subtotal) {
        return new DetalleCompra(null,null,material,BigDecimal.ONE,new BigDecimal(subtotal),new BigDecimal(subtotal),true,null);
    }
    @Test default void multitemConservaUnaCabeceraDosDetallesTotalEIdentidad() {
        CompraMaterial guardada=compras().guardarCompraConDetalles(cabecera(),List.of(detalle(300,"10.00"),detalle(301,"15.00")));
        assertNotNull(guardada.getIdCompra());
        assertEquals(new BigDecimal("25.00"),guardada.getTotal());
        var lista=compras().findAllActivas();
        assertEquals(1,lista.size());
        assertEquals(guardada.getIdCompra(),lista.getFirst().getIdCompra());
        assertEquals(2,numeroDetalles());
    }
    @Test default void listaVaciaONulaNoEscribeCabecera() {
        verificarRechazo(List.of());
        verificarRechazo(null);
        assertTrue(compras().findAllActivas().isEmpty());
        assertEquals(0,numeroDetalles());
    }
    private void verificarRechazo(List<DetalleCompra> detalles){
        Throwable causa=assertThrows(RuntimeException.class,()->compras().guardarCompraConDetalles(cabecera(),detalles));
        while(causa.getCause()!=null) causa=causa.getCause();
        assertInstanceOf(IllegalArgumentException.class,causa);
        assertEquals("Se requiere al menos un detalle de compra.",causa.getMessage());
    }
}
