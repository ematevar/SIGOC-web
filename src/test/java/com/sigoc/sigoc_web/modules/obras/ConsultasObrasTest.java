package com.sigoc.sigoc_web.modules.obras;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.AvancePartidaPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.BloqueoObraPort;
import com.sigoc.sigoc_web.modules.obras.domain.ports.out.PartidaPort;
import com.sigoc.sigoc_web.modules.obras.application.ConsultasObras;
import com.sigoc.sigoc_web.domain.ports.out.*;
import com.sigoc.sigoc_web.modules.obras.domain.models.Obra;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.Optional;
class ConsultasObrasTest {
 @Test void conservaSnapshotYDelegacionDelBloqueo(){
  var port=mock(BloqueoObraPort.class);var obra=new Obra();obra.setIdObra(9);obra.setNombre("Original");obra.setActivo(true);
  when(port.findByIdParaActualizar(9)).thenReturn(Optional.of(obra));
  var api=new ConsultasObras(port,mock(PartidaPort.class),mock(AvancePartidaPort.class));
  var vista=api.findByIdParaActualizar(9).orElseThrow();obra.setNombre("Cambio");obra.setActivo(false);
  assertEquals("Original",vista.nombre());assertTrue(vista.operable());verify(port).findByIdParaActualizar(9);verifyNoMoreInteractions(port);
 }
 @Test void preservaAusencia(){var api=new ConsultasObras(mock(BloqueoObraPort.class),mock(PartidaPort.class),mock(AvancePartidaPort.class));assertTrue(api.findById(3).isEmpty());}
}
