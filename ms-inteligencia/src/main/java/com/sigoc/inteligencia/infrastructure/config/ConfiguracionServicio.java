package com.sigoc.inteligencia.infrastructure.config;

import com.sigoc.inteligencia.application.port.in.LeerFacturaUseCase;
import com.sigoc.inteligencia.application.port.out.LectorDocumentoPort;
import com.sigoc.inteligencia.application.port.out.LectorQrPort;
import com.sigoc.inteligencia.application.service.LeerFacturaService;
import com.sigoc.inteligencia.domain.service.ComparadorQr;
import com.sigoc.inteligencia.domain.service.VerificadorFactura;
import com.sigoc.inteligencia.infrastructure.gemini.GeminiLectorAdapter;
import com.sigoc.inteligencia.infrastructure.gemini.GeminiProperties;
import com.sigoc.inteligencia.infrastructure.qr.ZxingLectorQrAdapter;
import com.sigoc.inteligencia.infrastructure.web.ClaveInternaFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Único lugar donde se conectan las piezas. El dominio y la aplicación no usan Spring;
 * aquí se decide qué adaptador implementa cada puerto.
 */
@Configuration
public class ConfiguracionServicio {

    @Bean
    GeminiProperties geminiProperties(
            @Value("${inteligencia.gemini.api-key:}") String apiKey,
            @Value("${inteligencia.gemini.modelo:gemini-3.5-flash-lite}") String modelo,
            @Value("${inteligencia.gemini.base-url:https://generativelanguage.googleapis.com}") String baseUrl,
            @Value("${inteligencia.gemini.timeout-segundos:40}") int timeout) {
        return new GeminiProperties(apiKey, modelo, baseUrl, timeout);
    }

    @Bean
    LectorDocumentoPort lectorDocumento(GeminiProperties props, JsonMapper jsonMapper) {
        return new GeminiLectorAdapter(props, jsonMapper);
    }

    @Bean
    LectorQrPort lectorQr() {
        return new ZxingLectorQrAdapter();
    }

    @Bean
    Clock reloj() {
        return Clock.system(ZoneId.of("America/Lima"));
    }

    @Bean
    LeerFacturaUseCase leerFactura(LectorDocumentoPort lector, LectorQrPort lectorQr, Clock reloj,
                                   @Value("${inteligencia.documento.max-bytes:2097152}") long maxBytes) {
        return new LeerFacturaService(lector, lectorQr, new VerificadorFactura(), new ComparadorQr(), reloj, maxBytes);
    }

    @Bean
    FilterRegistrationBean<ClaveInternaFilter> claveInterna(@Value("${inteligencia.clave-interna:}") String clave) {
        FilterRegistrationBean<ClaveInternaFilter> registro = new FilterRegistrationBean<>(new ClaveInternaFilter(clave));
        registro.addUrlPatterns("/api/*");
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registro;
    }
}
