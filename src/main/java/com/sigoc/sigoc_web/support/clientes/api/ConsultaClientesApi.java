package com.sigoc.sigoc_web.support.clientes.api;
import java.util.Optional;
public interface ConsultaClientesApi { Optional<ClienteVista> findById(Integer idCliente); }
