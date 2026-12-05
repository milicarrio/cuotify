package com.cuotify.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Los valores esperados del valor presente NO salen del mismo cálculo que el código
 * (que suma cuota por cuota en un loop). Salen de la fórmula cerrada de anualidad,
 * la misma que usa la función VA de Excel:
 *
 * <pre>
 *     VP = cuota × (1 − (1 + i)^−n) / i
 * </pre>
 *
 * Si dos caminos distintos llegan al mismo número, el test prueba algo de verdad.
 */
class CalculadoraDeAhorroTest {

    private static final Condiciones CONDICIONES = new Condiciones("carrefour", Alcance.delMedio("naranja-x"), null,
            LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

    private static final BigDecimal SESENTA_MIL = new BigDecimal("60000");

    private static final BeneficioCuotas SEIS_CUOTAS = new BeneficioCuotas(CONDICIONES, 6);
    private static final BeneficioCuotas DOCE_CUOTAS = new BeneficioCuotas(CONDICIONES, 12);
    private static final BeneficioDescuento DIEZ_POR_CIENTO =
            new BeneficioDescuento(CONDICIONES, new BigDecimal("10"), null);

    private static CalculadoraDeAhorro conTasa(String porcentaje) {
        return new CalculadoraDeAhorro(TasaMensual.dePorcentaje(porcentaje));
    }

    @Nested
    @DisplayName("cuotas sin interés")
    class Cuotas {

        @Test
        @DisplayName("valor presente de $60.000 en 6 cuotas al 4% mensual")
        void valorPresenteSeisCuotasAlCuatro() {
            // 10000 × (1 − 1.04^−6) / 0.04 = 52421.3686 -> 52421.37
            assertEquals(new BigDecimal("52421.37"), conTasa("4").valorPresenteDeCuotas(SEIS_CUOTAS, SESENTA_MIL));
        }

        @Test
        @DisplayName("el ahorro es el monto menos el valor presente")
        void ahorroSeisCuotasAlCuatro() {
            // 60000 − 52421.37
            assertEquals(new BigDecimal("7578.63"), conTasa("4").ahorroEnPesosDeHoy(SEIS_CUOTAS, SESENTA_MIL));
        }

        @Test
        @DisplayName("con tasa 0% las cuotas no ahorran nada")
        void tasaCeroNoAhorra() {
            assertEquals(new BigDecimal("0.00"), conTasa("0").ahorroEnPesosDeHoy(SEIS_CUOTAS, SESENTA_MIL));
        }

        @Test
        @DisplayName("12 cuotas ahorran más que 6 con la misma tasa")
        void masCuotasAhorranMas() {
            // 5000 × (1 − 1.04^−12) / 0.04 = 46925.3688 -> ahorro 60000 − 46925.37
            BigDecimal ahorroDoce = conTasa("4").ahorroEnPesosDeHoy(DOCE_CUOTAS, SESENTA_MIL);

            assertEquals(new BigDecimal("13074.63"), ahorroDoce);
            assertTrue(ahorroDoce.compareTo(conTasa("4").ahorroEnPesosDeHoy(SEIS_CUOTAS, SESENTA_MIL)) > 0);
        }

        @Test
        @DisplayName("la división en cuotas no exacta no pierde centavos")
        void divisionNoExacta() {
            // 100 / 3 no es exacto; con tasa 0 el valor presente tiene que volver a ser 100
            BeneficioCuotas tresCuotas = new BeneficioCuotas(CONDICIONES, 3);

            assertEquals(new BigDecimal("100.00"),
                    conTasa("0").valorPresenteDeCuotas(tresCuotas, new BigDecimal("100")));
        }
    }

    @Nested
    @DisplayName("descuentos")
    class Descuentos {

        @Test
        @DisplayName("el ahorro de un descuento es el descuento mismo, sin importar la tasa")
        void ahorroEsElDescuento() {
            assertEquals(new BigDecimal("6000.00"), conTasa("4").ahorroEnPesosDeHoy(DIEZ_POR_CIENTO, SESENTA_MIL));
            assertEquals(new BigDecimal("6000.00"), conTasa("0").ahorroEnPesosDeHoy(DIEZ_POR_CIENTO, SESENTA_MIL));
        }

        @Test
        @DisplayName("respeta el tope de reintegro")
        void respetaElTope() {
            BeneficioDescuento conTope = new BeneficioDescuento(CONDICIONES, new BigDecimal("30"), new BigDecimal("6000"));

            assertEquals(new BigDecimal("6000.00"), conTasa("4").ahorroEnPesosDeHoy(conTope, new BigDecimal("50000")));
        }
    }

    @Nested
    @DisplayName("descuento contra cuotas")
    class DescuentoContraCuotas {

        @Test
        @DisplayName("al 4% mensual, 6 cuotas le ganan a un 10% de descuento")
        void conTasaAltaGananLasCuotas() {
            CalculadoraDeAhorro calculadora = conTasa("4");

            assertTrue(calculadora.ahorroEnPesosDeHoy(SEIS_CUOTAS, SESENTA_MIL)
                    .compareTo(calculadora.ahorroEnPesosDeHoy(DIEZ_POR_CIENTO, SESENTA_MIL)) > 0);
        }

        @Test
        @DisplayName("al 1% mensual, la decisión se da vuelta: gana el descuento")
        void conTasaBajaGanaElDescuento() {
            // 10000 × (1 − 1.01^−6) / 0.01 = 57954.7647 -> ahorro 60000 − 57954.76
            CalculadoraDeAhorro calculadora = conTasa("1");
            BigDecimal ahorroCuotas = calculadora.ahorroEnPesosDeHoy(SEIS_CUOTAS, SESENTA_MIL);

            assertEquals(new BigDecimal("2045.24"), ahorroCuotas);
            assertTrue(calculadora.ahorroEnPesosDeHoy(DIEZ_POR_CIENTO, SESENTA_MIL).compareTo(ahorroCuotas) > 0);
        }
    }

    @Nested
    @DisplayName("validaciones")
    class Validaciones {

        @ParameterizedTest(name = "rechaza un monto de {0}")
        @ValueSource(strings = {"0", "-100"})
        @DisplayName("rechaza montos que no son positivos")
        void rechazaMontoNoPositivo(String monto) {
            BigDecimal valor = new BigDecimal(monto);

            assertThrows(IllegalArgumentException.class, () -> conTasa("4").ahorroEnPesosDeHoy(SEIS_CUOTAS, valor));
            assertThrows(IllegalArgumentException.class, () -> conTasa("4").valorPresenteDeCuotas(SEIS_CUOTAS, valor));
        }

        @Test
        @DisplayName("rechaza argumentos null")
        void rechazaNulls() {
            CalculadoraDeAhorro calculadora = conTasa("4");

            assertThrows(NullPointerException.class, () -> new CalculadoraDeAhorro(null));
            assertThrows(NullPointerException.class, () -> calculadora.ahorroEnPesosDeHoy(null, SESENTA_MIL));
            assertThrows(NullPointerException.class, () -> calculadora.ahorroEnPesosDeHoy(SEIS_CUOTAS, null));
            assertThrows(NullPointerException.class, () -> calculadora.valorPresenteDeCuotas(null, SESENTA_MIL));
        }
    }
}
