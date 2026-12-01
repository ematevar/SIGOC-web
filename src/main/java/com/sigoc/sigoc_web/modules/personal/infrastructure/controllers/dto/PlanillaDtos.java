package com.sigoc.sigoc_web.modules.personal.infrastructure.controllers.dto;
import com.sigoc.sigoc_web.modules.personal.domain.models.CierrePlanilla;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
public final class PlanillaDtos {
    private PlanillaDtos() {}
    public record CerrarPlanillaRequest(
            @NotNull Integer idObra,
            @NotNull LocalDate desde,
            @NotNull LocalDate hasta
    ) {
    }

    public record CierrePlanillaResponse(
            Integer idCierre,
            Integer idObra,
            LocalDate fechaInicioPeriodo,
            LocalDate fechaFinPeriodo,
            LocalDateTime fechaCierre,
            BigDecimal montoTotal,
            Integer idUsuario
    ) {
        public static CierrePlanillaResponse de(CierrePlanilla c) {
            return new CierrePlanillaResponse(c.getIdCierre(), c.getIdObra(), c.getFechaInicioPeriodo(),
                    c.getFechaFinPeriodo(), c.getFechaCierre(), c.getMontoTotal(), c.getIdUsuario());
        }
    }
}
