package com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto;

import com.sigoc.sigoc_web.modules.personal.domain.models.*;
import com.sigoc.sigoc_web.modules.personal.domain.ports.in.EnrolarRostroUseCase.EstadoEnrolamiento;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

public final class BiometriaDtos {

    public static final int CAPTURAS_MAXIMAS = 8;
    public static final int BYTES_MAXIMOS_POR_IMAGEN = 250 * 1024;
    private static final String PREFIJO_JPEG = "data:image/jpeg;base64,";
    /** Longitud Base64 de la imagen máxima más el prefijo data:image/jpeg;base64, */
    static final int CARACTERES_MAXIMOS = (BYTES_MAXIMOS_POR_IMAGEN + 2) / 3 * 4 + 23;

    private BiometriaDtos() {
    }

    public record CapturaRequest(
            @NotNull PasoVida paso,
            @NotBlank @Size(max = CARACTERES_MAXIMOS, message = "La imagen supera los 250 KB.") String imagenBase64
    ) {
        public CapturaFacial aDominio() {
            return new CapturaFacial(paso, decodificarJpeg(imagenBase64));
        }

        private static byte[] decodificarJpeg(String texto) {
            if (texto.startsWith("data:") && !texto.startsWith(PREFIJO_JPEG)) {
                throw new ReglaNegocioException("Solo se admiten imágenes image/jpeg.");
            }
            byte[] bytes;
            try {
                bytes = Base64.getDecoder().decode(
                        texto.startsWith(PREFIJO_JPEG) ? texto.substring(PREFIJO_JPEG.length()) : texto);
            } catch (IllegalArgumentException ex) {
                throw new ReglaNegocioException("La imagen no tiene un Base64 válido.");
            }
            if (bytes.length > BYTES_MAXIMOS_POR_IMAGEN) {
                throw new ReglaNegocioException("La imagen supera los 250 KB.");
            }
            if (bytes.length < 3 || bytes[0] != (byte) 0xFF || bytes[1] != (byte) 0xD8 || bytes[2] != (byte) 0xFF) {
                throw new ReglaNegocioException("Solo se admiten imágenes image/jpeg.");
            }
            return bytes;
        }

        /** Nunca imprime la imagen: es un dato biométrico. */
        @Override
        public String toString() {
            return "CapturaRequest[paso=" + paso + ", imagen=protegida]";
        }
    }

    public record EnrolarRostroRequest(
            @NotNull Boolean consentimiento,
            @NotEmpty @Size(max = CAPTURAS_MAXIMAS) List<@NotNull @Valid CapturaRequest> capturas
    ) {
    }

    public record MarcarAsistenciaFacialRequest(
            @NotBlank String idReto,
            @NotNull Integer idObra,
            @NotNull TipoMarcacion tipo,
            @NotEmpty @Size(max = CAPTURAS_MAXIMAS) List<@NotNull @Valid CapturaRequest> capturas,
            Integer idEmpleadoConfirmado
    ) {
    }

    public record EstadoRostroResponse(Integer idEmpleado, LocalDateTime fechaConsentimiento, double calidad) {
        public static EstadoRostroResponse de(EstadoEnrolamiento e) {
            return new EstadoRostroResponse(e.idEmpleado(), e.fechaConsentimiento(), e.calidad());
        }
    }

    public record RetoResponse(String idReto, List<PasoVida> pasos, Instant expiraEn) {
        public static RetoResponse de(RetoVida r) {
            return new RetoResponse(r.idReto(), r.pasos(), r.expiraEn());
        }
    }

    /** Datos mínimos para confirmar identidad en pantalla; sin DNI ni jornal. */
    public record EmpleadoReconocidoResponse(Integer idEmpleado, String nombresApellidos, String cargo) {
        static EmpleadoReconocidoResponse de(Empleado e) {
            return e == null ? null
                    : new EmpleadoReconocidoResponse(e.getIdEmpleado(), e.getNombresApellidos(), e.getCargo());
        }
    }

    public record MarcacionFacialResponse(
            PersonalDtos.AsistenciaResponse asistencia,
            EmpleadoReconocidoResponse empleado,
            double similitud,
            ClasificacionCoincidencia clasificacion
    ) {
        public static MarcacionFacialResponse de(ResultadoMarcacionFacial r) {
            return new MarcacionFacialResponse(
                    r.asistencia() == null ? null : PersonalDtos.AsistenciaResponse.de(r.asistencia()),
                    EmpleadoReconocidoResponse.de(r.empleado()), r.similitud(), r.clasificacion());
        }
    }
}
