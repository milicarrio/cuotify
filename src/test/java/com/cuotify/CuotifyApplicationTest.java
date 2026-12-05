package com.cuotify;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
