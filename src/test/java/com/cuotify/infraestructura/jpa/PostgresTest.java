package com.cuotify.infraestructura.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cuotify.aplicacion.RepositorioDeBeneficios;
import com.cuotify.aplicacion.RepositorioDeComercios;
import com.cuotify.aplicacion.RepositorioDeMediosDePago;
import com.cuotify.dominio.BeneficioCuotas;
import com.cuotify.dominio.BeneficioDescuento;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Condiciones;
import com.cuotify.dominio.MedioDePago;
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
            assertEquals(Optional.of(new MedioDePago("galicia", "Galicia Débito", TipoMedioDePago.TARJETA_DEBITO)),
                    medios.buscarPorId("galicia"));
            assertEquals(Optional.empty(), comercios.buscarPorId("jumbo"));
        }

        @Test
        @DisplayName("los beneficios de un comercio, cada uno con su tipo y sus días")
        void beneficiosDelComercio() {
            // "30.00" y no "30": la columna es NUMERIC(5,2) y la base devuelve dos
            // decimales. BigDecimal.equals distingue 30 de 30.00 (compareTo no), y
            // los records comparan con equals. Para los cálculos da lo mismo.
            Set<Object> esperados = Set.of(
                    new BeneficioDescuento(new Condiciones("carrefour", "naranja-x", EnumSet.of(DayOfWeek.WEDNESDAY),
                            DICIEMBRE_1, DICIEMBRE_31), new BigDecimal("30.00"), new BigDecimal("6000")),
                    new BeneficioDescuento(new Condiciones("carrefour", "mercado-pago", null,
                            DICIEMBRE_1, DICIEMBRE_31), new BigDecimal("15.00"), null),
                    new BeneficioCuotas(new Condiciones("carrefour", "naranja-x", null,
                            DICIEMBRE_1, DICIEMBRE_31), 6));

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
    }
}
