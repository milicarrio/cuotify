package com.cuotify;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Los datos reales de Córdoba (perfil "cordoba") se cargan a mano y cambian todo el
 * tiempo, así que no se testean sus números: este test solo verifica que la app
 * arranque con ellos. Como la app valida los CSV al arrancar (formato, fechas, ids
 * que existan en los catálogos), un error al cargar una promo rompe el CI y no
 * llega a producción.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("cordoba")
class DatosDeCordobaTest {

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("la app arranca con los datos reales de Córdoba y responde los catálogos")
    void arrancaConLosDatosReales() throws Exception {
        mvc.perform(get("/api/comercios")).andExpect(status().isOk());
        mvc.perform(get("/api/medios-de-pago")).andExpect(status().isOk());
        mvc.perform(get("/api/emisores")).andExpect(status().isOk());
        mvc.perform(get("/api/suscripciones")).andExpect(status().isOk());
    }
}
