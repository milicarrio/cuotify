package com.cuotify.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ResultadoComparacionTest {

    private static final MedioDePago NARANJA = new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO, "naranja-x", Red.VISA);
    private static final BigDecimal MONTO = new BigDecimal("60000");
    private static final Beneficio DIEZ_POR_CIENTO = new BeneficioDescuento(
            new Condiciones("carrefour", Alcance.delMedio("naranja-x"), null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)),
            new BigDecimal("10"), null);

    @Nested
    @DisplayName("datos derivados")
    class DatosDerivados {

        @Test
        @DisplayName("el costo en pesos de hoy es el monto menos el ahorro")
        void costoEsMontoMenosAhorro() {
            var resultado = new ResultadoComparacion(NARANJA, MONTO, DIEZ_POR_CIENTO, new BigDecimal("6000.00"));

            assertEquals(new BigDecimal("54000.00"), resultado.costoEnPesosDeHoy());
        }

        @Test
        @DisplayName("sin beneficio: ahorro cero, costo igual al monto y beneficio vacío")
        void sinBeneficio() {
            var resultado = ResultadoComparacion.sinBeneficio(NARANJA, MONTO);

            assertEquals(new BigDecimal("0.00"), resultado.ahorro());
            assertEquals(0, MONTO.compareTo(resultado.costoEnPesosDeHoy()));
            assertEquals(Optional.empty(), resultado.beneficioAplicado());
            assertFalse(resultado.tieneBeneficio());
        }

        @Test
        @DisplayName("con beneficio que ahorra, tieneBeneficio es verdadero")
        void tieneBeneficioConAhorro() {
            var resultado = new ResultadoComparacion(NARANJA, MONTO, DIEZ_POR_CIENTO, new BigDecimal("6000.00"));

            assertTrue(resultado.tieneBeneficio());
            assertEquals(Optional.of(DIEZ_POR_CIENTO), resultado.beneficioAplicado());
        }

        @Test
        @DisplayName("un beneficio que no ahorra nada no cuenta como beneficio")
        void beneficioSinAhorroNoCuenta() {
            var resultado = new ResultadoComparacion(NARANJA, MONTO, DIEZ_POR_CIENTO, BigDecimal.ZERO);

            assertFalse(resultado.tieneBeneficio());
        }
    }

    @Nested
    @DisplayName("validaciones")
    class Validaciones {

        @Test
        @DisplayName("rechaza un ahorro negativo")
        void rechazaAhorroNegativo() {
            assertThrows(IllegalArgumentException.class,
                    () -> new ResultadoComparacion(NARANJA, MONTO, DIEZ_POR_CIENTO, new BigDecimal("-1")));
        }

        @Test
        @DisplayName("rechaza un ahorro mayor al monto")
        void rechazaAhorroMayorAlMonto() {
            assertThrows(IllegalArgumentException.class,
                    () -> new ResultadoComparacion(NARANJA, MONTO, DIEZ_POR_CIENTO, new BigDecimal("60000.01")));
        }

        @Test
        @DisplayName("rechaza ahorro sin beneficio que lo explique")
        void rechazaAhorroSinBeneficio() {
            assertThrows(IllegalArgumentException.class,
                    () -> new ResultadoComparacion(NARANJA, MONTO, null, new BigDecimal("100")));
        }

        @Test
        @DisplayName("rechaza medio, monto o ahorro null")
        void rechazaNulls() {
            assertThrows(NullPointerException.class, () -> new ResultadoComparacion(null, MONTO, null, BigDecimal.ZERO));
            assertThrows(NullPointerException.class, () -> new ResultadoComparacion(NARANJA, null, null, BigDecimal.ZERO));
            assertThrows(NullPointerException.class, () -> new ResultadoComparacion(NARANJA, MONTO, null, null));
        }
    }
}
