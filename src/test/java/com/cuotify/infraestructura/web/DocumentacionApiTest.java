package com.cuotify.infraestructura.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * La documentación OpenAPI se genera sola leyendo el código. Estos tests avisan
 * si una actualización de Spring o de springdoc la rompe, o si el contrato
 * publicado deja de coincidir con el endpoint.
 *
 * <p>Misma configuración que {@code CuotifyApplicationTest}: Spring reutiliza el
 * contexto y no arranca la aplicación otra vez.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DocumentacionApiTest {

    private static final String OPERACION = "$.paths['/api/comparaciones'].get";

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("el contrato documenta el endpoint con sus parámetros y el error 400")
    void contrato() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Cuotify API"))
                // Los nombres salen del código compilado con -parameters. Si se pierden,
                // Swagger mostraría arg0, arg1... y "Try it out" mandaría una consulta rota.
                .andExpect(jsonPath(OPERACION + ".parameters[*].name")
                        .value(contains("comercio", "monto", "medios", "fecha", "tasa", "suscripciones")))
                .andExpect(jsonPath(OPERACION + ".parameters[?(@.required == true)].name")
                        .value(contains("comercio", "monto", "medios")))
                .andExpect(jsonPath(OPERACION + ".responses['200']").exists())
                .andExpect(jsonPath(OPERACION + ".responses['400'].content['application/problem+json']").exists());
    }

    @Test
    @DisplayName("el beneficio se documenta como descuento o cuotas, según el campo tipo")
    void beneficioUnoDeDos() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.BeneficioJson.oneOf", hasSize(2)))
                .andExpect(jsonPath("$.components.schemas.BeneficioJson.discriminator.propertyName").value("tipo"));
    }

    @Test
    @DisplayName("los dos tipos de beneficio documentan el relevamiento: fuente y fecha")
    void relevamiento() throws Exception {
        String relevamiento = "#/components/schemas/RelevamientoJson";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.DescuentoJson.properties.relevamiento['$ref']")
                        .value(relevamiento))
                .andExpect(jsonPath("$.components.schemas.CuotasJson.properties.relevamiento['$ref']")
                        .value(relevamiento))
                .andExpect(jsonPath("$.components.schemas.RelevamientoJson.properties.fuente.type").value("string"))
                .andExpect(jsonPath("$.components.schemas.RelevamientoJson.properties.fecha.format").value("date"));
    }

    @Test
    @DisplayName("los dos tipos de beneficio documentan la compra mínima")
    void compraMinima() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.DescuentoJson.properties.montoMinimo.type").value("number"))
                .andExpect(jsonPath("$.components.schemas.CuotasJson.properties.montoMinimo.type").value("number"));
    }

    @Test
    @DisplayName("documenta el parámetro de suscripciones y la suscripción que pide cada beneficio")
    void suscripciones() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/comparaciones'].get.parameters[?(@.name == 'suscripciones')].required")
                        .value(contains(false)))
                .andExpect(jsonPath("$.components.schemas.DescuentoJson.properties.suscripcionRequerida.type").value("string"))
                .andExpect(jsonPath("$.components.schemas.CuotasJson.properties.suscripcionRequerida.type").value("string"))
                .andExpect(jsonPath("$.paths['/api/suscripciones'].get").exists());
    }

    @Test
    @DisplayName("/swagger-ui.html lleva a la página de Swagger UI")
    void swaggerUi() throws Exception {
        mvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }
}
