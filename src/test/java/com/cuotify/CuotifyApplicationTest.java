package com.cuotify;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * La aplicación entera, con la configuración y los CSV de ejemplo reales: prueba
 * que todas las piezas estén bien conectadas.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CuotifyApplicationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("de punta a punta: lee los CSV de ejemplo y responde una comparación")
    void comparacionConLosDatosDeEjemplo() throws Exception {
        // Miércoles 09/12/2026 en Carrefour, según beneficios-ejemplo.csv:
        //   Mercado Pago: 15% sin tope              → ahorra 9000.00
        //   Naranja X: 30% los miércoles, tope 6000 → 6000.00; 6 cuotas al 4% → 7578.63; gana cuotas
        //   Galicia: sin beneficios en Carrefour    → 0.00
        mvc.perform(get("/api/comparaciones?comercio=carrefour&monto=60000"
                        + "&medios=galicia,naranja-x,mercado-pago&fecha=2026-12-09"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tasaMensual").value(4))
                .andExpect(jsonPath("$.resultados[0].medioDePago.id").value("mercado-pago"))
                .andExpect(jsonPath("$.resultados[0].ahorro").value(9000.00))
                .andExpect(jsonPath("$.resultados[1].medioDePago.id").value("naranja-x"))
                .andExpect(jsonPath("$.resultados[1].beneficio.tipo").value("CUOTAS"))
                .andExpect(jsonPath("$.resultados[2].medioDePago.id").value("galicia"))
                .andExpect(jsonPath("$.resultados[2].ahorro").value(0));
    }

    @Test
    @DisplayName("de punta a punta: una promo del emisor vale para todas sus tarjetas, y una de red para las de esa red")
    void promosPorEmisorYPorRed() throws Exception {
        // Jueves 10/12/2026 en Cordiez, $10.000, según beneficios-ejemplo.csv:
        //   "todas las del Galicia": 20% tope 4000 → 2000 con débito y con crédito
        //   "crédito Visa": 3 cuotas → Naranja X (crédito Visa) sí; Galicia Crédito (Mastercard) no
        mvc.perform(get("/api/comparaciones?comercio=cordiez&monto=10000"
                        + "&medios=naranja-x,galicia,galicia-credito&fecha=2026-12-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultados[0].medioDePago.id").value("galicia-credito"))
                .andExpect(jsonPath("$.resultados[0].ahorro").value(2000.00))
                .andExpect(jsonPath("$.resultados[0].medioDePago.emisorId").value("galicia"))
                .andExpect(jsonPath("$.resultados[0].beneficio.alcance.emisorId").value("galicia"))
                .andExpect(jsonPath("$.resultados[0].beneficio.alcance.medioDePagoId").doesNotExist())
                .andExpect(jsonPath("$.resultados[1].medioDePago.id").value("galicia"))
                .andExpect(jsonPath("$.resultados[1].ahorro").value(2000.00))
                .andExpect(jsonPath("$.resultados[2].medioDePago.id").value("naranja-x"))
                .andExpect(jsonPath("$.resultados[2].beneficio.cuotas").value(3))
                .andExpect(jsonPath("$.resultados[2].beneficio.alcance.red").value("VISA"))
                .andExpect(jsonPath("$.resultados[2].beneficio.alcance.tipoMedio").value("TARJETA_CREDITO"));
    }

    @Test
    @DisplayName("de punta a punta: fuente y fecha de relevamiento, con los datos que se conocen")
    void relevamiento() throws Exception {
        // Carrefour tiene fuente y fecha; la promo del Galicia en Cordiez, solo fuente;
        // la de crédito Visa, ninguna.
        mvc.perform(get("/api/comparaciones?comercio=carrefour&monto=60000&medios=mercado-pago&fecha=2026-12-09"))
                .andExpect(jsonPath("$.resultados[0].beneficio.relevamiento.fuente").value("ejemplo ficticio"))
                .andExpect(jsonPath("$.resultados[0].beneficio.relevamiento.fecha").value("2026-11-28"));
        mvc.perform(get("/api/comparaciones?comercio=cordiez&monto=10000&medios=galicia,naranja-x&fecha=2026-12-10"))
                .andExpect(jsonPath("$.resultados[0].beneficio.relevamiento.fuente").value("ejemplo ficticio"))
                .andExpect(jsonPath("$.resultados[0].beneficio.relevamiento.fecha").doesNotExist())
                .andExpect(jsonPath("$.resultados[1].beneficio.relevamiento").doesNotExist());
    }

    @Test
    @DisplayName("de punta a punta: con la compra mínima, la promo aplica arriba del mínimo y no debajo")
    void compraMinima() throws Exception {
        // El 15% de Mercado Pago en Carrefour pide una compra mínima de $20.000.
        mvc.perform(get("/api/comparaciones?comercio=carrefour&monto=60000&medios=mercado-pago&fecha=2026-12-09"))
                .andExpect(jsonPath("$.resultados[0].ahorro").value(9000.00))
                .andExpect(content().string(containsString("\"montoMinimo\":20000,")));
        mvc.perform(get("/api/comparaciones?comercio=carrefour&monto=10000&medios=mercado-pago&fecha=2026-12-09"))
                .andExpect(jsonPath("$.resultados[0].ahorro").value(0))
                .andExpect(jsonPath("$.resultados[0].beneficio").value(nullValue()));
    }

    @Test
    @DisplayName("de punta a punta: una promo que pide una suscripción aplica solo si se la declara")
    void suscripcion() throws Exception {
        // Martes 15/12/2026 en Cordiez, $10.000, con Naranja X: el 25% pide el Plan Turbo.
        // Sin él, Naranja X se queda con las 3 cuotas de "crédito Visa".
        mvc.perform(get("/api/comparaciones?comercio=cordiez&monto=10000&medios=naranja-x&fecha=2026-12-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultados[0].beneficio.tipo").value("CUOTAS"));
        mvc.perform(get("/api/comparaciones?comercio=cordiez&monto=10000&medios=naranja-x&fecha=2026-12-15"
                        + "&suscripciones=plan-turbo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultados[0].beneficio.porcentaje").value(25))
                .andExpect(jsonPath("$.resultados[0].beneficio.suscripcionRequerida").value("plan-turbo"))
                .andExpect(jsonPath("$.resultados[0].ahorro").value(2500.00));
    }

    @Test
    @DisplayName("de punta a punta: los catálogos salen de los CSV de ejemplo")
    void catalogos() throws Exception {
        mvc.perform(get("/api/comercios")).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/medios-de-pago")).andExpect(jsonPath("$.length()").value(4));
        mvc.perform(get("/api/emisores"))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].nombre").value("Banco Galicia"));
        mvc.perform(get("/api/suscripciones"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value("plan-turbo"));
    }

    @Test
    @DisplayName("sirve la página de prueba y sus archivos")
    void paginaDePrueba() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<script src=\"app.js\">")));
        mvc.perform(get("/app.js")).andExpect(status().isOk());
        mvc.perform(get("/estilos.css")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("el health check responde UP, sin detalles, y el resto de Actuator no se expone")
    void healthCheck() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
        mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/configprops")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("si un beneficio apunta a un medio que no está en el catálogo, la app no arranca y dice dónde")
    void noArrancaConReferenciasRotas() {
        var app = new SpringApplicationBuilder(CuotifyApplication.class).web(WebApplicationType.NONE);

        // Como argumento de línea de comandos, que le gana a application.properties.
        Exception error = assertThrows(Exception.class, () -> app.run(
                "--cuotify.archivos.beneficios=classpath:csv-invalidos/beneficios-con-medio-desconocido.csv").close());

        String mensajes = mensajesDeLaCadena(error);
        assertTrue(mensajes.contains("beneficios-con-medio-desconocido.csv"), mensajes);
        assertTrue(mensajes.contains("línea 2: medio de pago \"narnaja-x\" no está en el catálogo de medios de pago"),
                mensajes);
    }

    /** Spring envuelve la excepción original en varias capas; juntamos todos los mensajes. */
    private static String mensajesDeLaCadena(Throwable error) {
        var mensajes = new StringBuilder();
        for (Throwable t = error; t != null; t = t.getCause()) {
            mensajes.append(t.getMessage()).append('\n');
        }
        return mensajes.toString();
    }
}
