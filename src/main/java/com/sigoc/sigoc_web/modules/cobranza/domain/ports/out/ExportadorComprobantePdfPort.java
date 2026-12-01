package com.sigoc.sigoc_web.modules.cobranza.domain.ports.out;

import com.sigoc.sigoc_web.support.clientes.api.ClienteVista;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Comprobante;
import com.sigoc.sigoc_web.modules.obras.api.ObraVista;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.Valorizacion;

public interface ExportadorComprobantePdfPort {
    byte[] generarPdf(Comprobante comprobante, Valorizacion valorizacion, ObraVista obra, ClienteVista cliente);
}
