package com.cuotify.infraestructura.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cuotify.aplicacion.CompararMediosDePago;
import com.cuotify.dominio.Alcance;
import com.cuotify.dominio.Beneficio;
import com.cuotify.dominio.BeneficioCuotas;
import com.cuotify.dominio.BeneficioDescuento;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Condiciones;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.Relevamiento;
import com.cuotify.dominio.Suscripcion;
import com.cuotify.dominio.TasaMensual;
import com.cuotify.dominio.TipoMedioDePago;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Tests de la capa web: solo levantan Spring MVC (sin leer los CSV). El caso de
 * uso es el real, con repositorios en lambdas, así que se prueba de punta a
 * punta la traducción HTTP → consulta → JSON, sin mocks.
 */
@WebMvcTest(ComparacionController.class)
class ComparacionControllerTest {

    private static final MedioDePago NARANJA = new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO, "naranja-x", Red.VISA);
    private static final MedioDePago MERCADO_PAGO = new MedioDePago("mercado-pago", "Mercado Pago", TipoMedioDePago.BILLETERA_VIRTUAL, "mercado-pago", null);
    private static final Comercio CARREFOUR = new Comercio("carrefour", "Carrefour", "Supermercado");

    /** Miércoles 9 de diciembre de 2026, el "hoy" de estos tests. */
    private static final LocalDate HOY = LocalDate.of(2026, 12, 9);

    @TestConfiguration
    static class Configuracion {

        @Bean
        CompararMediosDePago compararMediosDePago() {
            Map<String, MedioDePago> medios = Map.of(NARANJA.id(), NARANJA, MERCADO_PAGO.id(), MERCADO_PAGO);
            List<Beneficio> beneficios = List.of(
                    new BeneficioDescuento(todoDiciembre(MERCADO_PAGO), new BigDecimal("10"), null,
                            new Relevamiento("https://ejemplo.com/promos", LocalDate.of(2026, 11, 28))),
                    new BeneficioCuotas(todoDiciembre(NARANJA), 6));
            ZoneId cordoba = ZoneId.of("America/Argentina/Cordoba");

            return new CompararMediosDePago(
                    id -> Optional.of(CARREFOUR).filter(c -> c.id().equals(id)),
                    id -> Optional.ofNullable(medios.get(id)),
                    comercioId -> beneficios,
                    id -> Optional.of(new Suscripcion("plan-turbo", "Plan Turbo (Naranja X)"))
                            .filter(s -> s.id().equals(id)),
                    TasaMensual.dePorcentaje("4"),
                    Clock.fixed(HOY.atStartOfDay(cordoba).toInstant(), cordoba));
        }

        private static Condiciones todoDiciembre(MedioDePago medio) {
            return new Condiciones("carrefour", Alcance.delMedio(medio.id()), null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
        }
    }

    @Autowired
    private MockMvc mvc;

    private ResultActions consultar(String parametros) throws Exception {
        return mvc.perform(get("/api/comparaciones?" + parametros));
    }

    @Nested
    @DisplayName("consultas válidas")
    class Validas {

        @Test
        @DisplayName("devuelve la compra, la tasa y los resultados ordenados, con el beneficio de cada medio")
        void respuestaCompleta() throws Exception {
            consultar("comercio=carrefour&monto=60000&medios=mercado-pago,naranja-x")
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.comercio.nombre").value("Carrefour"))
                    .andExpect(jsonPath("$.fecha").value("2026-12-09"))
                    .andExpect(jsonPath("$.tasaMensual").value(4))
                    .andExpect(jsonPath("$.resultados[*].medioDePago.id").value(contains("naranja-x", "mercado-pago")))
                    .andExpect(jsonPath("$.resultados[0].ahorro").value(7578.63))
                    .andExpect(jsonPath("$.resultados[0].costoEnPesosDeHoy").value(52421.37))
                    .andExpect(jsonPath("$.resultados[0].beneficio.tipo").value("CUOTAS"))
                    .andExpect(jsonPath("$.resultados[0].beneficio.cuotas").value(6))
                    .andExpect(jsonPath("$.resultados[1].beneficio.tipo").value("DESCUENTO"))
                    .andExpect(jsonPath("$.resultados[1].beneficio.porcentaje").value(10))
                    .andExpect(jsonPath("$.resultados[1].beneficio.tope").value(nullValue()))
                    // Como el tope: sin compra mínima, el campo está y vale null.
                    .andExpect(jsonPath("$.resultados[1].beneficio.montoMinimo").value(nullValue()))
                    .andExpect(jsonPath("$.resultados[1].beneficio.suscripcionRequerida").value(nullValue()));
        }

        @Test
        @DisplayName("recibe las suscripciones de quien consulta")
        void conSuscripciones() throws Exception {
            consultar("comercio=carrefour&monto=60000&medios=naranja-x&suscripciones=plan-turbo")
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("muestra el emisor y la red del medio, y del alcance solo los criterios que filtran")
        void emisorRedYAlcance() throws Exception {
            consultar("comercio=carrefour&monto=60000&medios=mercado-pago,naranja-x")
                    .andExpect(jsonPath("$.resultados[0].medioDePago.emisorId").value("naranja-x"))
                    .andExpect(jsonPath("$.resultados[0].medioDePago.red").value("VISA"))
                    .andExpect(jsonPath("$.resultados[1].medioDePago.red").value(nullValue()))
                    .andExpect(jsonPath("$.resultados[0].beneficio.alcance.medioDePagoId").value("naranja-x"))
                    .andExpect(jsonPath("$.resultados[0].beneficio.alcance.emisorId").doesNotExist())
                    .andExpect(jsonPath("$.resultados[0].beneficio.alcance.red").doesNotExist());
        }

        @Test
        @DisplayName("muestra de dónde salió el beneficio y cuándo se chequeó, y lo omite si no se sabe")
        void relevamiento() throws Exception {
            consultar("comercio=carrefour&monto=60000&medios=mercado-pago,naranja-x")
                    .andExpect(jsonPath("$.resultados[1].beneficio.relevamiento.fuente")
                            .value("https://ejemplo.com/promos"))
                    .andExpect(jsonPath("$.resultados[1].beneficio.relevamiento.fecha").value("2026-11-28"))
                    .andExpect(jsonPath("$.resultados[0].beneficio.relevamiento").doesNotExist());
        }

        @Test
        @DisplayName("con tasa explícita el ganador cambia, y la respuesta muestra la tasa usada")
        void tasaExplicita() throws Exception {
            consultar("comercio=carrefour&monto=60000&medios=mercado-pago,naranja-x&tasa=1")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tasaMensual").value(1))
                    .andExpect(jsonPath("$.resultados[0].medioDePago.id").value("mercado-pago"));
        }

        @Test
        @DisplayName("una tasa de 10 sale como 10, no en notación científica")
        void tasaSinNotacionCientifica() throws Exception {
            consultar("comercio=carrefour&monto=60000&medios=naranja-x&tasa=10")
                    .andExpect(content().string(containsString("\"tasaMensual\":10,")));
        }

        @Test
        @DisplayName("la fecha se recibe en ISO, aaaa-mm-dd")
        void fechaIso() throws Exception {
            consultar("comercio=carrefour&monto=60000&medios=naranja-x&fecha=2027-01-05")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.fecha").value("2027-01-05"))
                    .andExpect(jsonPath("$.resultados[0].beneficio").value(nullValue()));
        }
    }

    @Nested
    @DisplayName("consultas inválidas: 400 con ProblemDetail")
    class Invalidas {

        private ResultActions esperarError(String parametros, String detalle) throws Exception {
            return consultar(parametros)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.title").value("Consulta inválida"))
                    .andExpect(jsonPath("$.detail").value(detalle));
        }

        @Test
        @DisplayName("lista juntos el comercio y los medios desconocidos")
        void desconocidos() throws Exception {
            esperarError("comercio=jumbo&monto=60000&medios=naranja-x,uala",
                    "comercio \"jumbo\" desconocido; medio de pago \"uala\" desconocido")
                    .andExpect(jsonPath("$.errores").value(contains(
                            "comercio \"jumbo\" desconocido", "medio de pago \"uala\" desconocido")));
        }

        @Test
        @DisplayName("una suscripción desconocida")
        void suscripcionDesconocida() throws Exception {
            esperarError("comercio=carrefour&monto=60000&medios=naranja-x&suscripciones=plan-trubo",
                    "suscripción \"plan-trubo\" desconocida");
        }

        @Test
        @DisplayName("falta un parámetro obligatorio")
        void faltaParametro() throws Exception {
            esperarError("comercio=carrefour&medios=naranja-x", "falta el parámetro monto");
        }

        @Test
        @DisplayName("un monto que no es número")
        void montoNoNumerico() throws Exception {
            esperarError("comercio=carrefour&monto=mil&medios=naranja-x",
                    "el parámetro monto tiene un valor inválido: \"mil\" (se espera un número, con punto decimal)");
        }

        @Test
        @DisplayName("una fecha en dd/mm/aaaa: la API usa ISO")
        void fechaNoIso() throws Exception {
            esperarError("comercio=carrefour&monto=60000&medios=naranja-x&fecha=09/12/2026",
                    "el parámetro fecha tiene un valor inválido: \"09/12/2026\" (se espera aaaa-mm-dd)");
        }

        @Test
        @DisplayName("las reglas del dominio también llegan como 400")
        void reglasDelDominio() throws Exception {
            esperarError("comercio=carrefour&monto=0&medios=naranja-x", "el monto debe ser mayor a cero");
            esperarError("comercio=carrefour&monto=60000&medios=naranja-x&tasa=-1", "la tasa mensual no puede ser negativa");
        }
    }
}
