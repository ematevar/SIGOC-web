package com.sigoc.analitica;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "analitica.clave-interna=clave-de-prueba")
@AutoConfigureMockMvc
class ApiTest {

    @Autowired MockMvc mvc;

    private org.springframework.test.web.servlet.ResultActions enviar(String ruta, String json) throws Exception {
        return mvc.perform(post(ruta).header("X-Api-Key", "clave-de-prueba")
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void todoExigeClave() throws Exception {
        mvc.perform(post("/api/v1/tendencias")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/tendencias").header("X-Api-Key", "otra")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void admiteLaProduccionNormalizadaDeUnGrupoCompatible() throws Exception {
        String muestras = java.util.stream.IntStream.rangeClosed(1, 8)
                .mapToObj(i -> "{\"id\":\"" + i + "\",\"valores\":[" + (i == 8 ? Math.log(2) : 0) + "]}")
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
        enviar("/api/v1/anomalias", "{\"muestras\":" + muestras + "}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.suficiente").value(true))
                .andExpect(jsonPath("$.resultados.length()").value(8))
                .andExpect(jsonPath("$.resultados[7].id").value("8"))
                .andExpect(jsonPath("$.resultados[7].puntaje").isNumber());
    }

    @Test
    void respondeElContratoYRechazaEntradasInvalidas() throws Exception {
        enviar("/api/v1/riesgo-atraso", "{\"muestras\":[{\"id\":\"1\",\"tiempo\":0.5,\"brecha\":0.3,\"asistencia\":0.7,\"lluvia\":4}]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.resultados[0].id").value("1"))
                .andExpect(jsonPath("$.resultados[0].probabilidad").isNumber());
        enviar("/api/v1/anomalias", "{\"muestras\":[{\"id\":\"1\",\"valores\":[1]}]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.suficiente").value(false));
        enviar("/api/v1/tendencias", "{\"horizonte\":2,\"series\":[{\"id\":\"a\",\"valores\":[1,2,3]}]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.resultados[0].pronostico[1]").value(5.0));
        enviar("/api/v1/tendencias", "{\"horizonte\":99,\"series\":[]}").andExpect(status().isBadRequest());
        enviar("/api/v1/anomalias", "{\"muestras\":[{\"id\":\"1\",\"valores\":[]}]}").andExpect(status().isBadRequest());
        enviar("/api/v1/riesgo-atraso", "{}").andExpect(status().isBadRequest());
    }
}
