package com.sigoc.sigoc_web.infrastructure.controllers.dto;
import com.sigoc.sigoc_web.domain.models.Cliente;
import jakarta.validation.constraints.NotBlank;
/** Contrato HTTP del catalogo de clientes; nombres JSON conservados. */
public final class ClientesDtos {
    private ClientesDtos() {}
    public record GuardarClienteRequest(
            @NotBlank String tipoDocumento,
            @NotBlank String numeroDocumento,
            @NotBlank String nombreRazonSocial,
            @NotBlank String telefono,
            String correo,
            String direccion
    ) {
    }

    public record ClienteResponse(
            Integer idCliente,
            String tipoDocumento,
            String numeroDocumento,
            String nombreRazonSocial,
            String telefono,
            String correo,
            String direccion
    ) {
        public static ClienteResponse de(Cliente c) {
            return new ClienteResponse(c.getIdCliente(), c.getTipoDocumento(), c.getNumeroDocumento(),
                    c.getNombreRazonSocial(), c.getTelefono(), c.getCorreo(), c.getDireccion());
        }
    }

}
