package com.cuotify.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RelevamientoTest {

    private static final LocalDate PRIMERO_DE_DICIEMBRE = LocalDate.of(2026, 12, 1);

    @Nested
    @DisplayName("los datos")
    class Datos {

        @Test
        @DisplayName("la fuente y la fecha son opcionales, cada una por su lado")
        void opcionales() {
            assertTrue(new Relevamiento("https://ejemplo.com/promos", PRIMERO_DE_DICIEMBRE).tieneDatos());
            assertTrue(new Relevamiento("folleto del súper", null).tieneDatos());
            assertTrue(new Relevamiento(null, PRIMERO_DE_DICIEMBRE).tieneDatos());
            assertFalse(new Relevamiento(null, null).tieneDatos());
            assertFalse(Relevamiento.SIN_DATOS.tieneDatos());
        }

        @ParameterizedTest(name = "\"{0}\"")
        @ValueSource(strings = {"", " ", "\t"})
        @DisplayName("una fuente en blanco no vale: si no se sabe, va null")
        void fuenteEnBlanco(String fuente) {
            var error = assertThrows(IllegalArgumentException.class, () -> new Relevamiento(fuente, null));
            assertEquals("la fuente no puede estar en blanco: si no se sabe, va vacía", error.getMessage());
        }
    }

    @Nested
    @DisplayName("en los beneficios")
    class EnLosBeneficios {

        private final Condiciones condiciones = new Condiciones("carrefour", Alcance.delMedio("naranja-x"),
                Set.of(), PRIMERO_DE_DICIEMBRE, LocalDate.of(2026, 12, 31));

        @Test
        @DisplayName("sin indicarlo, un beneficio no tiene datos de relevamiento")
        void porDefectoSinDatos() {
            assertEquals(Relevamiento.SIN_DATOS,
                    new BeneficioDescuento(condiciones, new BigDecimal("10"), null).relevamiento());
            assertEquals(Relevamiento.SIN_DATOS, new BeneficioCuotas(condiciones, 6).relevamiento());
        }

        @Test
        @DisplayName("el relevamiento nunca es null: la ausencia de datos es SIN_DATOS")
        void nuncaNull() {
            assertThrows(NullPointerException.class,
                    () -> new BeneficioDescuento(condiciones, new BigDecimal("10"), null, null));
            assertThrows(NullPointerException.class, () -> new BeneficioCuotas(condiciones, 6, null));
        }

        @Test
        @DisplayName("no cambia el cálculo: el descuento es el mismo con o sin fuente")
        void noCambiaElCalculo() {
            var sinFuente = new BeneficioDescuento(condiciones, new BigDecimal("10"), null);
            var conFuente = new BeneficioDescuento(condiciones, new BigDecimal("10"), null,
                    new Relevamiento("ejemplo ficticio", PRIMERO_DE_DICIEMBRE));
            var monto = new BigDecimal("60000");
            assertEquals(sinFuente.calcularDescuento(monto), conFuente.calcularDescuento(monto));
        }
    }
}
