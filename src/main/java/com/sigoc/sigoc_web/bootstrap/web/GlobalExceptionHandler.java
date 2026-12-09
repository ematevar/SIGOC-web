package com.sigoc.sigoc_web.bootstrap.web;

import com.sigoc.sigoc_web.shared.kernel.exceptions.AccesoDenegadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.PagoRechazadoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.RecursoNoEncontradoException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEvento;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.support.auditoria.api.AuditoriaEventoPort;
import com.sigoc.sigoc_web.bootstrap.web.ErrorResponse;
import com.sigoc.sigoc_web.support.autorizacion.api.SesionHttp;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Clock;
import java.util.stream.Collectors;

/**
 * Traduce excepciones de dominio y técnicas a respuestas HTTP con mensajes claros
 * para el usuario final (equivalente a ClsConstantes.mensajeUsuario, RNF-08).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final AuditoriaEventoPort auditoriaPort;
    private final Clock clock;

    @Autowired
    public GlobalExceptionHandler(@Autowired(required = false) AuditoriaEventoPort auditoriaPort,
                                  @Autowired(required = false) Clock clock) {
        this.auditoriaPort = auditoriaPort;
        this.clock = clock != null ? clock : Clock.systemDefaultZone();
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<ErrorResponse> reglaNegocio(ReglaNegocioException ex) {
        return respuesta(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(PagoRechazadoException.class)
    public ResponseEntity<ErrorResponse> pagoRechazado(PagoRechazadoException ex) {
        return respuesta(HttpStatus.valueOf(422), ex.getMessage());
    }

    @ExceptionHandler(AccesoDenegadoException.class)
    public ResponseEntity<ErrorResponse> accesoDenegado(AccesoDenegadoException ex, HttpServletRequest request) {
        if (auditoriaPort != null) {
            try {
                UsuarioSesion actor = request != null ? SesionHttp.usuario(request) : null;
                String ruta = request != null ? request.getMethod() + " " + request.getRequestURI() : "desconocida";
                auditoriaPort.registrar(AuditoriaEvento.crear(
                        clock, actor, "ACCESO_DENEGADO_403", "seguridad", ruta, "DENEGADO", ex.getMessage()));
            } catch (Exception auditEx) {
                log.warn("No se pudo persistir evento de auditoría 403: {}", auditEx.getMessage());
            }
        }
        return respuesta(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorResponse> noEncontrado(RecursoNoEncontradoException ex) {
        return respuesta(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException.class)
    public ResponseEntity<ErrorResponse> noDisponible(com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException ex) {
        log.warn("Servicio no disponible: {}", ex.getMessage());
        return respuesta(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validacion(MethodArgumentNotValidException ex) {
        String mensaje = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return respuesta(HttpStatus.BAD_REQUEST, mensaje.isBlank() ? "Datos inválidos." : mensaje);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorResponse> formato(Exception ex) {
        return respuesta(HttpStatus.BAD_REQUEST, "Uno de los valores ingresados tiene un formato inválido.");
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> archivoGrande(org.springframework.web.multipart.MaxUploadSizeExceededException ex) {
        return respuesta(HttpStatus.valueOf(413), "El archivo supera el tamaño máximo permitido (2 MB). Elige uno más liviano.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> integridad(DataIntegrityViolationException ex) {
        log.warn("Violación de integridad: {}", ex.getMostSpecificCause().getMessage());
        String raw = String.valueOf(ex.getMostSpecificCause().getMessage()).toLowerCase();
        String mensaje;
        if (raw.contains("duplicate entry") || raw.contains("unique")) {
            if (raw.contains("ruc")) {
                mensaje = "Ya existe un proveedor registrado con ese número de RUC.";
            } else if (raw.contains("dni")) {
                mensaje = "Ya existe un trabajador registrado con ese número de DNI.";
            } else if (raw.contains("usuario_login")) {
                mensaje = "El nombre de usuario ya está en uso. Elige otro.";
            } else if (raw.contains("comprobante")) {
                mensaje = "Ya se registró ese número de comprobante para el proveedor seleccionado.";
            } else {
                mensaje = "El registro ya existe (valor duplicado). Verifica los datos ingresados.";
            }
            return respuesta(HttpStatus.CONFLICT, mensaje);
        }
        if (raw.contains("foreign key") || raw.contains("constraint fails")) {
            return respuesta(HttpStatus.CONFLICT,
                    "No se puede completar la operación porque el registro está relacionado con otros movimientos del sistema.");
        }
        return respuesta(HttpStatus.BAD_REQUEST,
                "Uno de los valores ingresados excede el límite permitido o tiene un formato inválido.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> generico(Exception ex) {
        if(ex instanceof org.springframework.web.ErrorResponse error){
            int estado=error.getStatusCode().value();
            String mensaje=switch(estado){
                case 404 -> "El recurso solicitado no existe.";
                case 405 -> "El metodo HTTP no esta permitido para este recurso.";
                case 413 -> "El archivo supera el tamaño máximo permitido (2 MB). Elige uno más liviano.";
                case 415 -> "El formato enviado no esta soportado.";
                default -> "No se pudo atender la solicitud con los parametros indicados.";
            };
            return ResponseEntity.status(error.getStatusCode()).headers(error.getHeaders()).body(ErrorResponse.of(estado,mensaje));
        }
        log.error("Error no controlado", ex);
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR,
                "No se pudo completar la operación solicitada. Se registró el detalle técnico en el log del sistema.");
    }

    private ResponseEntity<ErrorResponse> respuesta(HttpStatus status, String mensaje) {
        return ResponseEntity.status(status).body(ErrorResponse.of(status.value(), mensaje));
    }
}
