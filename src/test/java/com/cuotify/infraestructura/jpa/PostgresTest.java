package com.cuotify.infraestructura.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cuotify.aplicacion.Catalogos;
import com.cuotify.aplicacion.RepositorioDeBeneficios;
import com.cuotify.aplicacion.RepositorioDeComercios;
import com.cuotify.aplicacion.RepositorioDeMediosDePago;
import com.cuotify.dominio.Alcance;
import com.cuotify.dominio.BeneficioCuotas;
import com.cuotify.dominio.BeneficioDescuento;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Condiciones;
import com.cuotify.dominio.Emisor;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.Relevamiento;
import com.cuotify.dominio.Suscripcion;
import com.cuotify.dominio.TipoMedioDePago;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * La aplicación con el perfil {@code postgres}, contra un PostgreSQL real en un
 * contenedor: Flyway crea las tablas y carga los datos de ejemplo, Hibernate
 * valida que las entidades coincidan, y los adaptadores devuelven el dominio.
 *
 * <p>{@code @ServiceConnection} le pasa a Spring la URL, el usuario y la clave
 * del contenedor, que cambian en cada corrida.
 */
@RequiereDocker
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
class PostgresTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    private static final LocalDate DICIEMBRE_1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate DICIEMBRE_31 = LocalDate.of(2026, 12, 31);

    @Autowired
    private RepositorioDeComercios comercios;

    @Autowired
    private RepositorioDeMediosDePago medios;

    @Autowired
    private RepositorioDeBeneficios beneficios;

    @Autowired
    private Catalogos catalogos;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private MockMvc mvc;

    @Nested
    @DisplayName("los adaptadores devuelven el dominio")
    class Adaptadores {

        @Test
        @DisplayName("comercios y medios de pago por id")
        void catalogos() {
            assertEquals(Optional.of(new Comercio("carrefour", "Carrefour", "Supermercado")),
                    comercios.buscarPorId("carrefour"));
            assertEquals(Optional.of(new MedioDePago("galicia", "Galicia Débito", TipoMedioDePago.TARJETA_DEBITO, "galicia", Red.VISA)),
                    medios.buscarPorId("galicia"));
            assertEquals(Optional.empty(), comercios.buscarPorId("jumbo"));
        }

        @Test
        @DisplayName("los catálogos completos, con los datos de V2, V3 y V6")
        void catalogosCompletos() {
            assertEquals(2, catalogos.comercios().size());
            assertEquals(4, catalogos.mediosDePago().size());
            assertTrue(catalogos.emisores().contains(new Emisor("galicia", "Banco Galicia")));
            assertEquals(3, catalogos.emisores().size());
            assertEquals(List.of(new Suscripcion("plan-turbo", "Plan Turbo (Naranja X)")), catalogos.suscripciones());
        }

        @Test
        @DisplayName("los beneficios de un comercio, cada uno con su tipo y sus días")
        void beneficiosDelComercio() {
            // "30.00" y no "30": la columna es NUMERIC(5,2) y la base devuelve dos
            // decimales. BigDecimal.equals distingue 30 de 30.00 (compareTo no), y
            // los records comparan con equals. Para los cálculos da lo mismo.
            var ficticio = new Relevamiento("ejemplo ficticio", LocalDate.of(2026, 11, 28));
            Set<Object> esperados = Set.of(
                    new BeneficioDescuento(new Condiciones("carrefour", Alcance.delMedio("naranja-x"), EnumSet.of(DayOfWeek.WEDNESDAY),
                            DICIEMBRE_1, DICIEMBRE_31), new BigDecimal("30.00"), new BigDecimal("6000"), ficticio),
                    new BeneficioDescuento(new Condiciones("carrefour", Alcance.delMedio("mercado-pago"), null,
                            DICIEMBRE_1, DICIEMBRE_31, new BigDecimal("20000.00")), new BigDecimal("15.00"), null,
                            ficticio),
                    new BeneficioCuotas(new Condiciones("carrefour", Alcance.delMedio("naranja-x"), null,
                            DICIEMBRE_1, DICIEMBRE_31), 6, ficticio));

            assertEquals(esperados, Set.copyOf(beneficios.delComercio("carrefour")));
            assertEquals(List.of(), beneficios.delComercio("jumbo"));
        }
    }

    @Test
    @DisplayName("de punta a punta: la API responde lo mismo que con los CSV")
    void mismaRespuestaQueConCsv() throws Exception {
        // Los mismos valores que CuotifyApplicationTest, que usa los CSV.
        mvc.perform(get("/api/comparaciones?comercio=carrefour&monto=60000"
                        + "&medios=galicia,naranja-x,mercado-pago&fecha=2026-12-09"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultados[0].medioDePago.id").value("mercado-pago"))
                .andExpect(jsonPath("$.resultados[0].ahorro").value(9000.00))
                .andExpect(jsonPath("$.resultados[1].medioDePago.id").value("naranja-x"))
                .andExpect(jsonPath("$.resultados[1].ahorro").value(7578.63))
                .andExpect(jsonPath("$.resultados[2].medioDePago.id").value("galicia"))
                // La base guarda 15.00; la API muestra 15, igual que con los CSV.
                .andExpect(content().string(containsString("\"porcentaje\":15,")));
    }

    @Test
    @DisplayName("de punta a punta: promos por emisor y por red, igual que con los CSV")
    void promosPorEmisorYPorRed() throws Exception {
        // Los mismos valores que CuotifyApplicationTest. Los datos salen de la V3.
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
    @DisplayName("de punta a punta: fuente y fecha de relevamiento, igual que con los CSV")
    void relevamiento() throws Exception {
        // Los mismos valores que CuotifyApplicationTest. Los datos salen de la V4.
        mvc.perform(get("/api/comparaciones?comercio=carrefour&monto=60000&medios=mercado-pago&fecha=2026-12-09"))
                .andExpect(jsonPath("$.resultados[0].beneficio.relevamiento.fuente").value("ejemplo ficticio"))
                .andExpect(jsonPath("$.resultados[0].beneficio.relevamiento.fecha").value("2026-11-28"));
        mvc.perform(get("/api/comparaciones?comercio=cordiez&monto=10000&medios=galicia,naranja-x&fecha=2026-12-10"))
                .andExpect(jsonPath("$.resultados[0].beneficio.relevamiento.fuente").value("ejemplo ficticio"))
                .andExpect(jsonPath("$.resultados[0].beneficio.relevamiento.fecha").doesNotExist())
                .andExpect(jsonPath("$.resultados[1].beneficio.relevamiento").doesNotExist());
    }

    @Test
    @DisplayName("de punta a punta: compra mínima, igual que con los CSV")
    void compraMinima() throws Exception {
        // Los mismos valores que CuotifyApplicationTest. El mínimo sale de la V5.
        mvc.perform(get("/api/comparaciones?comercio=carrefour&monto=60000&medios=mercado-pago&fecha=2026-12-09"))
                .andExpect(jsonPath("$.resultados[0].beneficio.montoMinimo").value(20000))
                .andExpect(content().string(containsString("\"montoMinimo\":20000,")));
        mvc.perform(get("/api/comparaciones?comercio=carrefour&monto=10000&medios=mercado-pago&fecha=2026-12-09"))
                .andExpect(jsonPath("$.resultados[0].beneficio").value(nullValue()));
    }

    @Test
    @DisplayName("de punta a punta: suscripciones, igual que con los CSV")
    void suscripcion() throws Exception {
        // Los mismos valores que CuotifyApplicationTest. Los datos salen de la V6.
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

    @Nested
    @DisplayName("la base rechaza datos que el dominio rechazaría")
    class Restricciones {

        private void insertarBeneficio(String valores) {
            jdbc.sql("INSERT INTO beneficio (tipo, comercio_id, medio_de_pago_id, porcentaje, tope, cuotas, "
                    + "vigencia_desde, vigencia_hasta) VALUES (" + valores + ")").update();
        }

        @Test
        @DisplayName("foreign key: un medio de pago que no existe")
        void medioInexistente() {
            assertThrows(DataIntegrityViolationException.class, () -> insertarBeneficio(
                    "'DESCUENTO', 'carrefour', 'narnaja-x', 10, NULL, NULL, '2026-12-01', '2026-12-31'"));
        }

        @Test
        @DisplayName("foreign key: una suscripción que no existe")
        void suscripcionInexistente() {
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.sql(
                    "INSERT INTO beneficio (tipo, comercio_id, medio_de_pago_id, cuotas, vigencia_desde, vigencia_hasta, "
                            + "suscripcion_id) VALUES ('CUOTAS', 'carrefour', 'naranja-x', 6, '2026-12-01', '2026-12-31', "
                            + "'plan-trubo')").update());
        }

        @Test
        @DisplayName("un descuento con cuotas")
        void descuentoConCuotas() {
            assertThrows(DataIntegrityViolationException.class, () -> insertarBeneficio(
                    "'DESCUENTO', 'carrefour', 'naranja-x', 10, NULL, 6, '2026-12-01', '2026-12-31'"));
        }

        @Test
        @DisplayName("un porcentaje mayor a 100 y una vigencia invertida")
        void valoresFueraDeRango() {
            assertThrows(DataIntegrityViolationException.class, () -> insertarBeneficio(
                    "'DESCUENTO', 'carrefour', 'naranja-x', 130, NULL, NULL, '2026-12-01', '2026-12-31'"));
            assertThrows(DataIntegrityViolationException.class, () -> insertarBeneficio(
                    "'CUOTAS', 'carrefour', 'naranja-x', NULL, NULL, 6, '2026-12-31', '2026-12-01'"));
        }

        private void insertarCuotasConAlcance(String medio, String emisor, String red, String tipoMedio) {
            jdbc.sql("INSERT INTO beneficio (tipo, comercio_id, medio_de_pago_id, emisor_id, red, tipo_medio, "
                            + "cuotas, vigencia_desde, vigencia_hasta) "
                            + "VALUES ('CUOTAS', 'carrefour', ?, ?, ?, ?, 6, '2026-12-01', '2026-12-31')")
                    .params(medio, emisor, red, tipoMedio).update();
        }

        @Test
        @DisplayName("las reglas del alcance: al menos un criterio, y un medio puntual va solo")
        void reglasDelAlcance() {
            assertThrows(DataIntegrityViolationException.class, () -> insertarCuotasConAlcance(null, null, null, null));
            assertThrows(DataIntegrityViolationException.class,
                    () -> insertarCuotasConAlcance("naranja-x", "galicia", null, null));
            assertThrows(DataIntegrityViolationException.class,
                    () -> insertarCuotasConAlcance(null, null, "VISA", "BILLETERA_VIRTUAL"));
            assertThrows(DataIntegrityViolationException.class,
                    () -> insertarCuotasConAlcance(null, "galcia", null, null));
        }

        @Test
        @DisplayName("una tarjeta sin red o una billetera con red")
        void redSegunTipo() {
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.sql(
                    "INSERT INTO medio_de_pago (id, nombre, tipo, emisor_id, red) "
                            + "VALUES ('galicia-2', 'Galicia 2', 'TARJETA_DEBITO', 'galicia', NULL)").update());
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.sql(
                    "INSERT INTO medio_de_pago (id, nombre, tipo, emisor_id, red) "
                            + "VALUES ('mp-2', 'MP 2', 'BILLETERA_VIRTUAL', 'mercado-pago', 'VISA')").update());
        }

        @Test
        @DisplayName("un monto mínimo negativo")
        void minimoNegativo() {
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.sql(
                    "INSERT INTO beneficio (tipo, comercio_id, medio_de_pago_id, cuotas, vigencia_desde, "
                            + "vigencia_hasta, monto_minimo) "
                            + "VALUES ('CUOTAS', 'carrefour', 'naranja-x', 6, '2026-12-01', '2026-12-31', -1)").update());
        }

        @Test
        @DisplayName("una fuente en blanco: si no se sabe, va NULL")
        void fuenteEnBlanco() {
            for (String fuente : List.of("", "   ", "\t")) {
                assertThrows(DataIntegrityViolationException.class, () -> jdbc.sql(
                                "INSERT INTO beneficio (tipo, comercio_id, medio_de_pago_id, cuotas, vigencia_desde, "
                                        + "vigencia_hasta, fuente) "
                                        + "VALUES ('CUOTAS', 'carrefour', 'naranja-x', 6, '2026-12-01', '2026-12-31', ?)")
                        .param(fuente).update(), "fuente \"" + fuente + "\"");
            }
        }
    }
}
