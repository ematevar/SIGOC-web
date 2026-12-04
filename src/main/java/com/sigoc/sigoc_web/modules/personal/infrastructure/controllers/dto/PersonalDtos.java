package com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto;

import com.sigoc.sigoc_web.modules.personal.domain.models.Asistencia;
import com.sigoc.sigoc_web.modules.personal.domain.models.Empleado;
import com.sigoc.sigoc_web.modules.personal.domain.models.MetodoMarcacion;
import com.sigoc.sigoc_web.modules.personal.domain.models.ProduccionEmpleado;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class PersonalDtos {

    private PersonalDtos() {
    }

    public record GuardarEmpleadoRequest(
            @NotBlank String nombresApellidos,
            @NotBlank String dni,
            @NotBlank String cargo,
            @NotNull BigDecimal jornalDiario,
            @NotNull LocalDate fechaIngreso
    ) {
    }

    public record EmpleadoResponse(
            Integer idEmpleado,
            String nombresApellidos,
            String dni,
            String cargo,
            BigDecimal jornalDiario,
            LocalDate fechaIngreso
    ) {
        public static EmpleadoResponse de(Empleado e) {
            return new EmpleadoResponse(
                    e.getIdEmpleado(),
                    e.getNombresApellidos(),
                    e.getDni(),
                    e.getCargo(),
                    e.getJornalDiario(),
                    e.getFechaIngreso()
            );
        }
    }

    public record RegistrarAsistenciaRequest(
            @NotNull Integer idEmpleado,
            @NotNull Integer idObra,
            @NotNull LocalDate fecha,
            LocalTime horaEntrada,
            LocalTime horaSalida,
            @NotBlank String estado
    ) {
    }

    public record FilaAsistenciaRequest(
            @NotNull Integer idEmpleado,
            @NotBlank String estado,
            LocalTime horaEntrada,
            LocalTime horaSalida
    ) {
    }

    public record RegistrarAsistenciaLoteRequest(
            @NotNull Integer idObra,
            @NotNull LocalDate fecha,
            @NotEmpty @jakarta.validation.constraints.Size(max=200) @Valid List<@NotNull FilaAsistenciaRequest> filas
    ) {
    }

    public record AsistenciaResponse(
            Integer idAsistencia,
            Integer idEmpleado,
            Integer idObra,
            LocalDate fecha,
            LocalTime horaEntrada,
            LocalTime horaSalida,
            String estado,
            MetodoMarcacion metodoEntrada,
            MetodoMarcacion metodoSalida,
            BigDecimal confianzaEntrada,
            BigDecimal confianzaSalida
    ) {
        public static AsistenciaResponse de(Asistencia a) {
            return new AsistenciaResponse(
                    a.getIdAsistencia(),
                    a.getIdEmpleado(),
                    a.getIdObra(),
                    a.getFecha(),
                    a.getHoraEntrada(),
                    a.getHoraSalida(),
                    a.getEstado(),
                    a.getMetodoEntrada(),
                    a.getMetodoSalida(),
                    a.getConfianzaEntrada(),
                    a.getConfianzaSalida()
            );
        }
    }

    public record RegistrarProduccionRequest(
            @NotNull Integer idEmpleado,
            @NotNull Integer idPartida,
            @NotNull LocalDate fecha,
            @NotNull BigDecimal cantidadProducida
    ) {
    }

    public record ProduccionResponse(
            Integer idProduccion,
            Integer idEmpleado,
            Integer idPartida,
            LocalDate fecha,
            BigDecimal cantidadProducida
    ) {
        public static ProduccionResponse de(ProduccionEmpleado p) {
            return new ProduccionResponse(
                    p.getIdProduccion(),
                    p.getIdEmpleado(),
                    p.getIdPartida(),
                    p.getFecha(),
                    p.getCantidadProducida()
            );
        }
    }
}
