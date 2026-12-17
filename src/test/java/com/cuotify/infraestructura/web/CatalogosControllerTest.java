package com.cuotify.infraestructura.web;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cuotify.aplicacion.Catalogos;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Emisor;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.Suscripcion;
import com.cuotify.dominio.TipoMedioDePago;
import com.cuotify.infraestructura.csv.CatalogosEnMemoria;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CatalogosController.class)
class CatalogosControllerTest {

    @TestConfiguration
    static class Datos {
        @Bean
        Catalogos catalogos() {
            return new CatalogosEnMemoria(
                    List.of(new Comercio("cordiez", "Cordiez", "Supermercado"),
                            new Comercio("carrefour", "Carrefour", "Supermercado"),
                            new Comercio("atomo", "Átomo", "Supermercado")),
                    List.of(new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO, "naranja-x",
                                    Red.VISA),
                            new MedioDePago("mercado-pago", "Mercado Pago", TipoMedioDePago.BILLETERA_VIRTUAL,
                                    "mercado-pago", null)),
                    List.of(new Emisor("naranja-x", "Naranja X"), new Emisor("galicia", "Banco Galicia")),
                    List.of(new Suscripcion("plan-turbo", "Plan Turbo (Naranja X)"),
                            new Suscripcion("meli-plus", "Meli+ (Mercado Pago)")));
        }
    }

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("los comercios salen por nombre, en orden alfabético castellano")
    void comercios() throws Exception {
        // Comparando Strings, "Átomo" iría último: la Á tiene un código mayor que la Z.
        mvc.perform(get("/api/comercios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre").value(contains("Átomo", "Carrefour", "Cordiez")));
    }

    @Test
    @DisplayName("los medios de pago traen tipo, emisor y red")
    void mediosDePago() throws Exception {
        mvc.perform(get("/api/medios-de-pago"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(contains("mercado-pago", "naranja-x")))
                .andExpect(jsonPath("$[1].tipo").value("TARJETA_CREDITO"))
                .andExpect(jsonPath("$[1].emisorId").value("naranja-x"))
                .andExpect(jsonPath("$[1].red").value("VISA"));
    }

    @Test
    @DisplayName("los emisores, con su nombre para mostrar")
    void emisores() throws Exception {
        mvc.perform(get("/api/emisores"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(contains("galicia", "naranja-x")))
                .andExpect(jsonPath("$[0].nombre").value("Banco Galicia"));
    }

    @Test
    @DisplayName("las suscripciones salen por nombre")
    void suscripciones() throws Exception {
        mvc.perform(get("/api/suscripciones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(contains("meli-plus", "plan-turbo")))
                .andExpect(jsonPath("$[1].nombre").value("Plan Turbo (Naranja X)"));
    }
}
