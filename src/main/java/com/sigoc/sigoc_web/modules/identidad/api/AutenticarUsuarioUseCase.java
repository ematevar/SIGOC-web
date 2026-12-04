package com.sigoc.sigoc_web.modules.identidad.api;

import com.sigoc.sigoc_web.shared.kernel.OperacionSoloLectura;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;

/**
 * CU-01: Autenticación con captcha y bloqueo temporal por intentos fallidos.
 */
public interface AutenticarUsuarioUseCase {
    @OperacionSoloLectura
    String generarCaptcha();

    UsuarioSesion iniciarSesion(String usuario, String clave, String captchaEsperado, String captchaIngresado);
    UsuarioSesion iniciarSesionDesdeOrigen(String usuario, String clave, String captchaEsperado, String captchaIngresado, String origen);
}
