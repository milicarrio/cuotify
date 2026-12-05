package com.cuotify.dominio;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BeneficioDescuentoTest {

    private static final Condiciones CONDICIONES = new Condiciones("carrefour", Alcance.delMedio("naranja-x"), null,
            LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

    private static BeneficioDescuento descuento(String porcentaje, String tope) {
        return new BeneficioDescuento(CONDICIONES, new BigDecimal(porcentaje),
                tope == null ? null : new BigDecimal(tope));
    }

    @Nested
    @DisplayName("cálculo del descuento")
    class CalculoDelDescuento {

        @Test
        @DisplayName("aplica el porcentaje cuando no hay tope")
        void aplicaElPorcentajeSinTope() {
            assertEquals(new BigDecimal("2000.00"), descuento("20", null).calcularDescuento(new BigDecimal("10000")));
        }

        @Test
        @DisplayName("corta el descuento en el tope de reintegro")
        void cortaElDescuentoEnElTope() {
            // 30% de 50000 serían 15000, pero el tope deja 6000
            assertEquals(new BigDecimal("6000.00"), descuento("30", "6000").calcularDescuento(new BigDecimal("50000")));
        }

        @Test
        @DisplayName("no aplica el tope cuando el descuento queda por debajo")
        void noAplicaElTopeSiElDescuentoEsMenor() {
            assertEquals(new BigDecimal("3000.00"), descuento("30", "6000").calcularDescuento(new BigDecimal("10000")));
        }

        @Test
        @DisplayName("redondea a dos decimales")
        void redondeaADosDecimales() {
            // 15% de 1234.57 = 185.1855 -> 185.19
            assertEquals(new BigDecimal("185.19"), descuento("15", null).calcularDescuento(new BigDecimal("1234.57")));
        }

        @Test
        @DisplayName("un descuento de 0% no descuenta nada")
        void ceroPorCientoNoDescuenta() {
            assertEquals(new BigDecimal("0.00"), descuento("0", null).calcularDescuento(new BigDecimal("10000")));
        }

        @Test
        @DisplayName("un descuento de 100% sin tope descuenta todo el monto")
        void cienPorCientoDescuentaTodo() {
            assertEquals(new BigDecimal("10000.00"), descuento("100", null).calcularDescuento(new BigDecimal("10000")));
        }
    }

    @Nested
    @DisplayName("tope de reintegro")
    class TopeDeReintegro {

        @Test
        @DisplayName("se guarda con dos decimales")
        void elTopeSeGuardaConDosDecimales() {
            assertEquals(new BigDecimal("6000.00"), descuento("30", "6000").topeReintegro());
        }

        @Test
        @DisplayName("tieneTope distingue con y sin tope")
        void tieneTope() {
            assertTrue(descuento("30", "6000").tieneTope());
            assertFalse(descuento("30", null).tieneTope());
        }
    }

    @Nested
    @DisplayName("validaciones al construir")
    class Validaciones {

        @ParameterizedTest(name = "rechaza {0}%")
        @ValueSource(strings = {"-5", "-0.01", "100.01", "101"})
        @DisplayName("rechaza porcentajes fuera de 0 a 100")
        void rechazaPorcentajeFueraDeRango(String porcentaje) {
            assertThrows(IllegalArgumentException.class, () -> descuento(porcentaje, null));
        }

        @ParameterizedTest(name = "acepta {0}%")
        @ValueSource(strings = {"0", "100"})
        @DisplayName("acepta los bordes 0 y 100")
        void aceptaLosBordes(String porcentaje) {
            assertDoesNotThrow(() -> descuento(porcentaje, null));
        }

        @Test
        @DisplayName("rechaza un tope negativo")
        void rechazaTopeNegativo() {
            assertThrows(IllegalArgumentException.class, () -> descuento("20", "-1"));
        }

        @Test
        @DisplayName("rechaza condiciones o porcentaje null")
        void rechazaNulls() {
            assertThrows(NullPointerException.class, () -> new BeneficioDescuento(null, BigDecimal.TEN, null));
            assertThrows(NullPointerException.class, () -> new BeneficioDescuento(CONDICIONES, null, null));
        }
    }

    @Test
    @DisplayName("aplicaA delega en las condiciones")
    void aplicaADelegaEnLasCondiciones() {
        Compra enCarrefour = new Compra(new Comercio("carrefour", "Carrefour", "Supermercado"),
                new BigDecimal("10000"), LocalDate.of(2026, 12, 9));
        MedioDePago naranja = new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO, "naranja-x", Red.VISA);
        MedioDePago otro = new MedioDePago("mercado-pago", "Mercado Pago", TipoMedioDePago.BILLETERA_VIRTUAL, "mercado-pago", null);

        assertTrue(descuento("20", null).aplicaA(enCarrefour, naranja));
        assertFalse(descuento("20", null).aplicaA(enCarrefour, otro));
    }
}
