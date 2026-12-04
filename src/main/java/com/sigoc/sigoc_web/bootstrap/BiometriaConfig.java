package com.sigoc.sigoc_web.bootstrap;

import com.sigoc.sigoc_web.modules.personal.domain.ports.out.MotorReconocimientoFacialPort;
import com.sigoc.sigoc_web.modules.personal.infrastructure.adapters.MotorFacialOpenCvAdapter;
import com.sigoc.sigoc_web.modules.personal.infrastructure.adapters.MotorFacialSimuladoAdapter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import java.nio.file.Path;
import java.util.Locale;

/** Selección del motor facial: {@code sigoc.biometria.motor=simulado|opencv}. */
@Configuration
public class BiometriaConfig {

    @Bean
    public MotorReconocimientoFacialPort motorFacial(
            @Value("${sigoc.biometria.motor}") String motor,
            @Value("${sigoc.biometria.modelos-dir:models/face}") String directorio,
            Environment entorno) {
        return switch (motor.trim().toLowerCase(Locale.ROOT)) {
            case "opencv" -> new MotorFacialOpenCvAdapter(Path.of(directorio));
            case "simulado" -> motorFacialSimulado(entorno);
            default -> throw new IllegalStateException("sigoc.biometria.motor debe ser opencv o simulado.");
        };
    }

    public MotorReconocimientoFacialPort motorFacialSimulado(Environment entorno) {
        if (!entorno.acceptsProfiles(Profiles.of("test")) || entorno.acceptsProfiles(Profiles.of("prod", "seguro", "local"))) {
            throw new IllegalStateException("El motor biométrico simulado solo está permitido en pruebas aisladas.");
        }
        return new MotorFacialSimuladoAdapter();
    }
}
