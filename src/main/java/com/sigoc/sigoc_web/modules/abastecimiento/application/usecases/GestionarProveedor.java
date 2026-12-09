package com.sigoc.sigoc_web.modules.abastecimiento.application.usecases;

import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.Proveedor;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in.GestionarProveedorUseCase;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.ProveedorPort;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;
import com.sigoc.sigoc_web.shared.kernel.ValidadorSigoc;

import java.util.List;

/**
 * CU-09: Gestión de proveedores con validación de RUC único.
 */
public class GestionarProveedor implements GestionarProveedorUseCase {

    private final ProveedorPort proveedorPort;

    public GestionarProveedor(ProveedorPort proveedorPort) {
        this.proveedorPort = proveedorPort;
    }

    @Override
    public List<Proveedor> listar(UsuarioSesion actor) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.VER_PROVEEDORES);
        return proveedorPort.findAllActivos();
    }

    @Override
    public Proveedor guardar(UsuarioSesion actor, Integer idProveedor, String razonSocial,
                             String ruc, String telefono, String direccion) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_PROVEEDORES);
        if (razonSocial == null || razonSocial.isBlank()) {
            throw new ReglaNegocioException("Completa el campo obligatorio: razon_social.");
        }
        String rucLimpio = ruc == null ? "" : ruc.trim();
        ValidadorSigoc.validarRuc(rucLimpio);
        // El teléfono es opcional, pero si se informa debe ser un número peruano válido.
        if (telefono != null && !telefono.isBlank()) {
            ValidadorSigoc.validarTelefono(telefono);
        }
        if (proveedorPort.existsByRuc(rucLimpio, idProveedor)) {
            throw new ReglaNegocioException("Ya existe un proveedor registrado con el RUC " + rucLimpio + " (RF-09).");
        }

        Proveedor proveedor;
        if (idProveedor != null) {
            proveedor = proveedorPort.findById(idProveedor)
                    .filter(Proveedor::isActivo)
                    .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el proveedor."));
        } else {
            proveedor = new Proveedor();
            proveedor.setActivo(true);
        }

        proveedor.setRazonSocial(razonSocial.trim());
        proveedor.setRuc(rucLimpio);
        proveedor.setTelefono(telefono == null || telefono.isBlank() ? null : telefono.trim());
        proveedor.setDireccion(direccion == null || direccion.isBlank() ? null : direccion.trim());
        return proveedorPort.guardar(proveedor);
    }

    @Override
    public void eliminar(UsuarioSesion actor, Integer idProveedor) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GESTIONAR_PROVEEDORES);
        if (idProveedor == null || idProveedor <= 0) {
            throw new ReglaNegocioException("Selecciona un proveedor válido.");
        }
        proveedorPort.findById(idProveedor)
                .filter(Proveedor::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el proveedor."));
        proveedorPort.desactivar(idProveedor);
    }
}
