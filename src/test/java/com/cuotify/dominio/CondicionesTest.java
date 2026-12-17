package com.cuotify.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class CondicionesTest {

    private static final Comercio CARREFOUR = new Comercio("carrefour", "Carrefour", "Supermercado");
    private static final MedioDePago NARANJA = new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO, "naranja-x", Red.VISA);

    /** Miércoles 9 de diciembre de 2026. */
    private static final LocalDate MIERCOLES = LocalDate.of(2026, 12, 9);

    /** Condiciones de Naranja X en Carrefour, vigentes todo diciembre de 2026. */
    private static Condiciones deDiciembre(Set<DayOfWeek> dias) {
        return new Condiciones("carrefour", Alcance.delMedio("naranja-x"), dias,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    }

    private static Compra compraEl(LocalDate fecha) {
        return new Compra(CARREFOUR, new BigDecimal("10000"), fecha);
    }

    @Nested
    @DisplayName("reglas de aplicabilidad")
    class ReglasDeAplicabilidad {

        @Test
        @DisplayName("aplica cuando coinciden comercio, medio, día y vigencia")
        void aplicaCuandoTodoCoincide() {
            Condiciones losMiercoles = deDiciembre(EnumSet.of(DayOfWeek.WEDNESDAY));

            assertTrue(losMiercoles.aplicaA(compraEl(MIERCOLES), NARANJA));
        }

        @Test
        @DisplayName("no aplica en un día de semana distinto")
        void noAplicaOtroDiaDeSemana() {
            Condiciones losMiercoles = deDiciembre(EnumSet.of(DayOfWeek.WEDNESDAY));

            assertFalse(losMiercoles.aplicaA(compraEl(MIERCOLES.plusDays(1)), NARANJA));
        }

        @ParameterizedTest(name = "aplica el {0}")
        @EnumSource(DayOfWeek.class)
        @DisplayName("sin días declarados aplica todos los días")
        void sinDiasAplicaSiempre(DayOfWeek dia) {
            LocalDate fecha = MIERCOLES.with(TemporalAdjusters.nextOrSame(dia));

            assertTrue(deDiciembre(null).aplicaA(compraEl(fecha), NARANJA));
        }

        @Test
        @DisplayName("un set de días vacío equivale a todos los días")
        void setVacioEsTodosLosDias() {
            assertEquals(EnumSet.allOf(DayOfWeek.class), deDiciembre(Set.of()).diasAplicables());
        }

        @Test
        @DisplayName("no aplica antes del inicio de vigencia")
        void noAplicaAntesDeLaVigencia() {
            assertFalse(deDiciembre(null).aplicaA(compraEl(LocalDate.of(2026, 11, 30)), NARANJA));
        }

        @Test
        @DisplayName("no aplica después del fin de vigencia")
        void noAplicaDespuesDeLaVigencia() {
            assertFalse(deDiciembre(null).aplicaA(compraEl(LocalDate.of(2027, 1, 1)), NARANJA));
        }

        @Test
        @DisplayName("aplica en los bordes de la vigencia, inclusive")
        void aplicaEnLosBordesDeLaVigencia() {
            Condiciones condiciones = deDiciembre(null);

            assertTrue(condiciones.aplicaA(compraEl(LocalDate.of(2026, 12, 1)), NARANJA));
            assertTrue(condiciones.aplicaA(compraEl(LocalDate.of(2026, 12, 31)), NARANJA));
        }

        @Test
        @DisplayName("aplica en una vigencia de un solo día")
        void aplicaEnVigenciaDeUnDia() {
            Condiciones soloElMiercoles = new Condiciones("carrefour", Alcance.delMedio("naranja-x"), null, MIERCOLES, MIERCOLES);

            assertTrue(soloElMiercoles.aplicaA(compraEl(MIERCOLES), NARANJA));
        }

        @Test
        @DisplayName("no aplica con otro medio de pago")
        void noAplicaConOtroMedio() {
            MedioDePago otro = new MedioDePago("mercado-pago", "Mercado Pago", TipoMedioDePago.BILLETERA_VIRTUAL, "mercado-pago", null);

            assertFalse(deDiciembre(null).aplicaA(compraEl(MIERCOLES), otro));
        }

        @Test
        @DisplayName("no aplica en otro comercio")
        void noAplicaEnOtroComercio() {
            Comercio otro = new Comercio("cordiez", "Cordiez", "Supermercado");

            assertFalse(deDiciembre(null).aplicaA(new Compra(otro, new BigDecimal("10000"), MIERCOLES), NARANJA));
        }
    }

    @Nested
    @DisplayName("compra mínima")
    class CompraMinima {

        /** Condiciones de diciembre, todos los días, con un monto mínimo de compra. */
        private Condiciones conMinimo(String minimo) {
            return new Condiciones("carrefour", Alcance.delMedio("naranja-x"), null,
                    LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), new BigDecimal(minimo));
        }

        // compraEl(...) es una compra de $10.000.

        @Test
        @DisplayName("no aplica si el monto es menor al mínimo")
        void noAplicaDebajoDelMinimo() {
            assertFalse(conMinimo("20000").aplicaA(compraEl(MIERCOLES), NARANJA));
        }

        @Test
        @DisplayName("aplica si el monto es igual al mínimo: el mínimo se incluye")
        void aplicaEnElMinimo() {
            assertTrue(conMinimo("10000").aplicaA(compraEl(MIERCOLES), NARANJA));
        }

        @Test
        @DisplayName("aplica si el monto supera el mínimo")
        void aplicaArribaDelMinimo() {
            assertTrue(conMinimo("9999.99").aplicaA(compraEl(MIERCOLES), NARANJA));
        }

        @Test
        @DisplayName("sin mínimo aplica con cualquier monto")
        void sinMinimo() {
            Compra deUnPeso = new Compra(CARREFOUR, new BigDecimal("1"), MIERCOLES);

            assertTrue(deDiciembre(null).aplicaA(deUnPeso, NARANJA));
            assertEquals(null, deDiciembre(null).montoMinimo());
        }

        @Test
        @DisplayName("rechaza un mínimo negativo")
        void rechazaMinimoNegativo() {
            var error = assertThrows(IllegalArgumentException.class, () -> conMinimo("-1"));
            assertEquals("el monto mínimo de compra no puede ser negativo", error.getMessage());
        }
    }

    @Nested
    @DisplayName("suscripción requerida")
    class SuscripcionRequerida {

        /** Condiciones de diciembre, todos los días, que piden el Plan Turbo. */
        private static final Condiciones CON_PLAN_TURBO = new Condiciones("carrefour", Alcance.delMedio("naranja-x"),
                null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), null, "plan-turbo");

        @Test
        @DisplayName("aplica si quien compra tiene la suscripción")
        void aplicaConLaSuscripcion() {
            assertTrue(CON_PLAN_TURBO.aplicaA(compraEl(MIERCOLES), NARANJA, Set.of("plan-turbo")));
        }

        @Test
        @DisplayName("no aplica si quien compra no tiene ninguna suscripción")
        void noAplicaSinSuscripciones() {
            assertFalse(CON_PLAN_TURBO.aplicaA(compraEl(MIERCOLES), NARANJA, Set.of()));
        }

        @Test
        @DisplayName("no aplica si quien compra tiene otras suscripciones, pero no esa")
        void noAplicaConOtraSuscripcion() {
            assertFalse(CON_PLAN_TURBO.aplicaA(compraEl(MIERCOLES), NARANJA, Set.of("meli-plus")));
        }

        @Test
        @DisplayName("sin decir las suscripciones, se asume que no tiene ninguna")
        void sinDecirLasSuscripciones() {
            assertFalse(CON_PLAN_TURBO.aplicaA(compraEl(MIERCOLES), NARANJA));
        }

        @Test
        @DisplayName("una promo que no pide suscripción aplica tenga o no suscripciones")
        void sinRequisito() {
            Condiciones sinRequisito = deDiciembre(null);

            assertTrue(sinRequisito.aplicaA(compraEl(MIERCOLES), NARANJA, Set.of()));
            assertTrue(sinRequisito.aplicaA(compraEl(MIERCOLES), NARANJA, Set.of("plan-turbo")));
            assertEquals(null, sinRequisito.suscripcionRequerida());
        }

        @Test
        @DisplayName("tener la suscripción no salta las otras condiciones")
        void noSaltaLasOtrasCondiciones() {
            LocalDate enero = LocalDate.of(2027, 1, 6);

            assertFalse(CON_PLAN_TURBO.aplicaA(compraEl(enero), NARANJA, Set.of("plan-turbo")));
        }

        @Test
        @DisplayName("rechaza una suscripción requerida en blanco")
        void rechazaEnBlanco() {
            var error = assertThrows(IllegalArgumentException.class, () -> new Condiciones("carrefour",
                    Alcance.delMedio("naranja-x"), null, MIERCOLES, MIERCOLES, null, " "));
            assertEquals("la suscripción requerida no puede estar en blanco: si no pide ninguna, va null",
                    error.getMessage());
        }

        @Test
        @DisplayName("rechaza un conjunto de suscripciones null")
        void rechazaSuscripcionesNull() {
            assertThrows(NullPointerException.class, () -> CON_PLAN_TURBO.aplicaA(compraEl(MIERCOLES), NARANJA, null));
        }
    }

    @Nested
    @DisplayName("validaciones e inmutabilidad")
    class Validaciones {

        @Test
        @DisplayName("rechaza una vigencia invertida")
        void rechazaVigenciaInvertida() {
            assertThrows(IllegalArgumentException.class, () -> new Condiciones(
                    "carrefour", Alcance.delMedio("naranja-x"), null, LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 1)));
        }

        @Test
        @DisplayName("rechaza ids y fechas null")
        void rechazaNulls() {
            LocalDate hoy = MIERCOLES;
            assertThrows(NullPointerException.class, () -> new Condiciones(null, Alcance.delMedio("naranja-x"), null, hoy, hoy));
            assertThrows(NullPointerException.class, () -> new Condiciones("carrefour", null, null, hoy, hoy));
            assertThrows(NullPointerException.class, () -> new Condiciones("carrefour", Alcance.delMedio("naranja-x"), null, null, hoy));
            assertThrows(NullPointerException.class, () -> new Condiciones("carrefour", Alcance.delMedio("naranja-x"), null, hoy, null));
        }

        @Test
        @DisplayName("el set de días que devuelve es inmutable")
        void elSetDeDiasEsInmutable() {
            Condiciones losMiercoles = deDiciembre(EnumSet.of(DayOfWeek.WEDNESDAY));

            assertThrows(UnsupportedOperationException.class,
                    () -> losMiercoles.diasAplicables().add(DayOfWeek.FRIDAY));
        }

        @Test
        @DisplayName("modificar el set original no cambia las condiciones")
        void copiaDefensivaDelSetDeDias() {
            Set<DayOfWeek> dias = EnumSet.of(DayOfWeek.WEDNESDAY);
            Condiciones losMiercoles = deDiciembre(dias);

            dias.add(DayOfWeek.FRIDAY);

            assertEquals(EnumSet.of(DayOfWeek.WEDNESDAY), losMiercoles.diasAplicables());
        }
    }
}
