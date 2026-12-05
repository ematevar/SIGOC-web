package com.sigoc.inteligencia.infrastructure.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Prueba el servicio completo por HTTP, sin llave de Gemini (no sale a internet). */
@SpringBootTest(properties = {
        "inteligencia.clave-interna=clave-de-prueba",
        "inteligencia.gemini.api-key=",
        "spring.config.import="
})
@AutoConfigureMockMvc
class ApiServicioTest {

    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0};

    @Autowired
    MockMvc mvc;

    @Test
    void sinClaveInternaNoAtiende() throws Exception {
        mvc.perform(get("/api/v1/estado"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTORIZADO"));
        mvc.perform(get("/api/v1/estado").header("X-Api-Key", "otra-clave"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void estadoIndicaSiLaIaEstaConfigurada() throws Exception {
        mvc.perform(get("/api/v1/estado").header("X-Api-Key", "clave-de-prueba"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contrato").value("v1"))
                .andExpect(jsonPath("$.lecturaFacturas").value("NO_CONFIGURADA"));
    }

    @Test
    void sinLlaveDeGeminiResponde503ParaQueSigocUseElLlenadoManual() throws Exception {
        mvc.perform(multipart("/api/v1/facturas/lecturas")
                        .file(new MockMultipartFile("archivo", "factura.jpg", "image/jpeg", JPG))
                        .header("X-Api-Key", "clave-de-prueba"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("LECTOR_NO_DISPONIBLE"));
    }

    @Test
    void archivoQueNoEsImagenNiPdfSeRechaza() throws Exception {
        mvc.perform(multipart("/api/v1/facturas/lecturas")
                        .file(new MockMultipartFile("archivo", "factura.jpg", "image/jpeg", "<script>".getBytes()))
                        .header("X-Api-Key", "clave-de-prueba"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DOCUMENTO_INVALIDO"));
    }

    @Test
    void sinArchivoSeRechaza() throws Exception {
        mvc.perform(multipart("/api/v1/facturas/lecturas").header("X-Api-Key", "clave-de-prueba"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DOCUMENTO_INVALIDO"));
    }

    @Test
    void elChequeoDeSaludNoNecesitaClave() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
