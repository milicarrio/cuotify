package com.cuotify.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ComparadorTest {

    private static final Comercio CARREFOUR = new Comercio("carrefour", "Carrefour", "Supermercado");

    private static final MedioDePago GALICIA = new MedioDePago("galicia", "Galicia", TipoMedioDePago.TARJETA_DEBITO);
    private static final MedioDePago MERCADO_PAGO = new MedioDePago("mercado-pago", "Mercado Pago", TipoMedioDePago.BILLETERA_VIRTUAL);
    private static final MedioDePago NARANJA = new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO);
    private static final List<MedioDePago> TODOS = List.of(NARANJA, MERCADO_PAGO, GALICIA);

    /** Compra de $60.000 en Carrefour el miércoles 9 de diciembre de 2026. */
    private static final Compra COMPRA = new Compra(CARREFOUR, new BigDecimal("60000"), LocalDate.of(2026, 12, 9));

    private static final Comparador AL_4_POR_CIENTO = comparadorConTasa("4");

    private static Comparador comparadorConTasa(String porcentaje) {
        return new Comparador(new CalculadoraDeAhorro(TasaMensual.dePorcentaje(porcentaje)));
    }

    private static Condiciones enCarrefourEnDiciembre(MedioDePago medio) {
        return new Condiciones("carrefour", medio.id(), null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    }

    private static BeneficioDescuento descuento(MedioDePago medio, String porcentaje, String tope) {
        return new BeneficioDescuento(enCarrefourEnDiciembre(medio), new BigDecimal(porcentaje),
                tope == null ? null : new BigDecimal(tope));
    }

    private static BeneficioCuotas cuotas(MedioDePago medio, int cantidad) {
        return new BeneficioCuotas(enCarrefourEnDiciembre(medio), cantidad);
    }

    @Nested
    @DisplayName("orden de los resultados")
    class Orden {

        @Test
        @DisplayName("ordena del mayor ahorro al menor")
        void ordenaPorMayorAhorro() {
            List<Beneficio> beneficios = List.of(
                    descuento(NARANJA, "10", null),        // 6000
                    descuento(MERCADO_PAGO, "20", null),   // 12000
                    descuento(GALICIA, "5", null));        // 3000

            List<ResultadoComparacion> resultados = AL_4_POR_CIENTO.comparar(COMPRA, TODOS, beneficios);

            assertEquals(List.of(MERCADO_PAGO, NARANJA, GALICIA), medios(resultados));
        }

        @Test
        @DisplayName("ante igual ahorro entre medios, ordena por nombre")
        void empateEntreMediosPorNombre() {
            List<Beneficio> beneficios = List.of(
                    descuento(NARANJA, "10", null),
                    descuento(GALICIA, "10", null));

            List<ResultadoComparacion> resultados = AL_4_POR_CIENTO.comparar(COMPRA, TODOS, beneficios);

            // Galicia y Naranja empatan en 6000; Mercado Pago sin beneficio queda último
            assertEquals(List.of(GALICIA, NARANJA, MERCADO_PAGO), medios(resultados));
        }

        @Test
        @DisplayName("sin beneficios, todos aparecen con ahorro cero ordenados por nombre")
        void sinBeneficios() {
            List<ResultadoComparacion> resultados = AL_4_POR_CIENTO.comparar(COMPRA, TODOS, List.of());

            assertEquals(List.of(GALICIA, MERCADO_PAGO, NARANJA), medios(resultados));
            assertTrue(resultados.stream().noneMatch(ResultadoComparacion::tieneBeneficio));
        }

        @Test
        @DisplayName("un medio sin beneficio aparece igual, no se descarta")
        void medioSinBeneficioAparece() {
            List<ResultadoComparacion> resultados =
                    AL_4_POR_CIENTO.comparar(COMPRA, TODOS, List.of(descuento(NARANJA, "10", null)));

            assertEquals(3, resultados.size());
            assertFalse(resultados.get(2).tieneBeneficio());
        }
    }

    @Nested
    @DisplayName("mejor beneficio de cada medio")
    class MejorBeneficioDeCadaMedio {

        @Test
        @DisplayName("entre dos descuentos se queda con el que más ahorra, no los suma")
        void noAcumulaDescuentos() {
            BeneficioDescuento veinte = descuento(NARANJA, "20", null);
            List<Beneficio> beneficios = List.of(descuento(NARANJA, "10", null), veinte);

            ResultadoComparacion resultado = soloNaranja(AL_4_POR_CIENTO, beneficios);

            assertSame(veinte, resultado.beneficio());
            assertEquals(new BigDecimal("12000.00"), resultado.ahorro());
        }

        @Test
        @DisplayName("al 4% mensual, 6 cuotas le ganan a un 10% del mismo medio")
        void conTasaAltaGananLasCuotas() {
            BeneficioCuotas seisCuotas = cuotas(NARANJA, 6);
            List<Beneficio> beneficios = List.of(descuento(NARANJA, "10", null), seisCuotas);

            ResultadoComparacion resultado = soloNaranja(AL_4_POR_CIENTO, beneficios);

            assertSame(seisCuotas, resultado.beneficio());
            assertEquals(new BigDecimal("7578.63"), resultado.ahorro());
        }

        @Test
        @DisplayName("al 1% mensual, con los mismos beneficios gana el descuento")
        void conTasaBajaGanaElDescuento() {
            BeneficioDescuento diez = descuento(NARANJA, "10", null);
            List<Beneficio> beneficios = List.of(diez, cuotas(NARANJA, 6));

            ResultadoComparacion resultado = soloNaranja(comparadorConTasa("1"), beneficios);

            assertSame(diez, resultado.beneficio());
        }

        @Test
        @DisplayName("si un descuento y unas cuotas ahorran lo mismo, prefiere el descuento")
        void empateEntreDescuentoYCuotasPrefiereDescuento() {
            // 6 cuotas al 4% ahorran 7578.63; un 20% con ese tope ahorra exactamente lo mismo
            BeneficioDescuento conTopeIgual = descuento(NARANJA, "20", "7578.63");
            BeneficioCuotas seisCuotas = cuotas(NARANJA, 6);

            // en los dos órdenes, para que no dependa de cuál aparece primero
            assertSame(conTopeIgual, soloNaranja(AL_4_POR_CIENTO, List.of(conTopeIgual, seisCuotas)).beneficio());
            assertSame(conTopeIgual, soloNaranja(AL_4_POR_CIENTO, List.of(seisCuotas, conTopeIgual)).beneficio());
        }

        @Test
        @DisplayName("ignora beneficios de otro comercio, de otro medio o fuera de vigencia")
        void ignoraBeneficiosQueNoAplican() {
            List<Beneficio> beneficios = List.of(
                    new BeneficioDescuento(new Condiciones("cordiez", "naranja-x", null,
                            LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)), new BigDecimal("50"), null),
                    descuento(MERCADO_PAGO, "50", null),
                    new BeneficioDescuento(new Condiciones("carrefour", "naranja-x", null,
                            LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)), new BigDecimal("50"), null));

            assertFalse(soloNaranja(AL_4_POR_CIENTO, beneficios).tieneBeneficio());
        }
    }

    @Nested
    @DisplayName("mejor opción")
    class MejorOpcion {

        @Test
        @DisplayName("devuelve el primero de la comparación")
        void devuelveElMasConveniente() {
            List<Beneficio> beneficios = List.of(descuento(NARANJA, "10", null), cuotas(MERCADO_PAGO, 12));

            ResultadoComparacion mejor = AL_4_POR_CIENTO.mejorOpcion(COMPRA, TODOS, beneficios).orElseThrow();

            // 12 cuotas al 4% ahorran 13074.63, más que el 10% de Naranja
            assertEquals(MERCADO_PAGO, mejor.medioDePago());
        }

        @Test
        @DisplayName("sin medios disponibles devuelve vacío")
        void sinMediosDevuelveVacio() {
            assertTrue(AL_4_POR_CIENTO.mejorOpcion(COMPRA, List.of(), List.of()).isEmpty());
        }
    }

    @Test
    @DisplayName("rechaza argumentos null")
    void rechazaNulls() {
        assertThrows(NullPointerException.class, () -> new Comparador(null));
        assertThrows(NullPointerException.class, () -> AL_4_POR_CIENTO.comparar(null, TODOS, List.of()));
        assertThrows(NullPointerException.class, () -> AL_4_POR_CIENTO.comparar(COMPRA, null, List.of()));
        assertThrows(NullPointerException.class, () -> AL_4_POR_CIENTO.comparar(COMPRA, TODOS, null));
    }

    private static ResultadoComparacion soloNaranja(Comparador comparador, List<Beneficio> beneficios) {
        return comparador.comparar(COMPRA, List.of(NARANJA), beneficios).get(0);
    }

    private static List<MedioDePago> medios(List<ResultadoComparacion> resultados) {
        return resultados.stream().map(ResultadoComparacion::medioDePago).toList();
    }
}
