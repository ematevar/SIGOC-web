package com.sigoc.sigoc_web.modules.cobranza.infrastructure.controllers.dto;

import com.sigoc.sigoc_web.modules.cobranza.api.RecuperarCapturaUseCase.ResultadoProveedor;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record ResolverCapturaRequest(
        @NotNull @PositiveOrZero Long versionEsperada,
        @NotBlank @Size(max=30) String proveedor,
        @NotBlank @Size(max=64) @Pattern(regexp="[A-Za-z0-9_-]+") String orden,
        @Size(max=80) String captura,
        @DecimalMin(value="0",inclusive=false) @Digits(integer=12,fraction=2) BigDecimal monto,
        @Pattern(regexp="[A-Z]{3}") String moneda,
        @NotNull ResultadoProveedor resultado,
        @NotBlank @Size(max=200) String referencia,
        @NotBlank @Pattern(regexp="(?i)[0-9a-f]{64}") String huellaSha256) {}
