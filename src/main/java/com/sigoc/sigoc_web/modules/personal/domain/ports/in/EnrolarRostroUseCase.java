package com.sigoc.sigoc_web.modules.personal.domain.ports.in;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.modules.personal.domain.models.CapturaFacial;
import com.sigoc.sigoc_web.shared.kernel.OperacionSoloLectura;

import java.time.LocalDateTime;
import java.util.List;

public interface EnrolarRostroUseCase {

    /** Estado publicable de una plantilla; nunca incluye el vector. */
    record EstadoEnrolamiento(Integer idEmpleado, LocalDateTime fechaConsentimiento, double calidad) {}

    @OperacionSoloLectura
    List<EstadoEnrolamiento> estadoEnrolamiento(UsuarioSesion actor);

    EstadoEnrolamiento enrolar(UsuarioSesion actor, Integer idEmpleado, boolean consentimiento,
                               List<CapturaFacial> capturas);

    void revocar(UsuarioSesion actor, Integer idEmpleado);
}
