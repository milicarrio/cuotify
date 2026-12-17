package com.cuotify.aplicacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cuotify.dominio.Alcance;
import com.cuotify.dominio.Beneficio;
import com.cuotify.dominio.BeneficioCuotas;
import com.cuotify.dominio.BeneficioDescuento;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Condiciones;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.ResultadoComparacion;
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

/**
 * Tests del caso de uso sin Spring y sin infraestructura: los repositorios son
 * interfaces de un método, así que alcanza con lambdas sobre mapas.
 */
class CompararMediosDePagoTest {

    private static final Comercio CARREFOUR = new Comercio("carrefour", "Carrefour", "Supermercado");
    private static final MedioDePago NARANJA = new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO, "naranja-x", Red.VISA);
    private static final MedioDePago MERCADO_PAGO = new MedioDePago("mercado-pago", "Mercado Pago", TipoMedioDePago.BILLETERA_VIRTUAL, "mercado-pago", null);

    private static final Map<String, Comercio> COMERCIOS = Map.of(CARREFOUR.id(), CARREFOUR);
    private static final Map<String, MedioDePago> MEDIOS = Map.of(NARANJA.id(), NARANJA, MERCADO_PAGO.id(), MERCADO_PAGO);
    private static final Map<String, Suscripcion> SUSCRIPCIONES =
            Map.of("plan-turbo", new Suscripcion("plan-turbo", "Plan Turbo (Naranja X)"));

    /** Miércoles 9 de diciembre de 2026, el "hoy" de estos tests. */
    private static final LocalDate HOY = LocalDate.of(2026, 12, 9);
    private static final ZoneId CORDOBA = ZoneId.of("America/Argentina/Cordoba");
    private static final Clock RELOJ = Clock.fixed(HOY.atStartOfDay(CORDOBA).toInstant(), CORDOBA);

    private static final BigDecimal SESENTA_MIL = new BigDecimal("60000");

    private static Condiciones vigenteSolo(MedioDePago medio, LocalDate dia) {
        return new Condiciones("carrefour", Alcance.delMedio(medio.id()), null, dia, dia);
    }

    private static Condiciones todoDiciembre(MedioDePago medio) {
        return new Condiciones("carrefour", Alcance.delMedio(medio.id()), null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    }

    private static CompararMediosDePago casoDeUso(List<Beneficio> beneficios) {
        return new CompararMediosDePago(
                id -> Optional.ofNullable(COMERCIOS.get(id)),
                id -> Optional.ofNullable(MEDIOS.get(id)),
                comercioId -> beneficios.stream()
                        .filter(b -> b.condiciones().comercioId().equals(comercioId))
                        .toList(),
                id -> Optional.ofNullable(SUSCRIPCIONES.get(id)),
                TasaMensual.dePorcentaje("4"),
                RELOJ);
    }

    private static ConsultaDeComparacion consulta(List<String> medios, LocalDate fecha, TasaMensual tasa) {
        return new ConsultaDeComparacion("carrefour", SESENTA_MIL, medios, fecha, tasa);
    }

    @Nested
    @DisplayName("comparación")
    class ComparacionTest {

        @Test
        @DisplayName("traduce los ids, compara y devuelve la compra, la tasa y los resultados ordenados")
        void comparaYOrdena() {
            List<Beneficio> beneficios = List.of(
                    new BeneficioDescuento(todoDiciembre(MERCADO_PAGO), new BigDecimal("10"), null),
                    new BeneficioCuotas(todoDiciembre(NARANJA), 6));

            Comparacion comparacion = casoDeUso(beneficios)
                    .ejecutar(consulta(List.of("mercado-pago", "naranja-x"), null, null));

            assertEquals(CARREFOUR, comparacion.compra().comercio());
            assertEquals(List.of(NARANJA, MERCADO_PAGO),
                    comparacion.resultados().stream().map(ResultadoComparacion::medioDePago).toList());
            assertEquals(new BigDecimal("7578.63"), comparacion.mejorOpcion().orElseThrow().ahorro());
        }

        @Test
        @DisplayName("solo le pasa al comparador los beneficios del comercio de la compra")
        void pideLosBeneficiosDelComercio() {
            Beneficio deOtroComercio = new BeneficioDescuento(new Condiciones("cordiez", Alcance.delMedio("naranja-x"), null,
                    LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)), new BigDecimal("50"), null);

            Comparacion comparacion = casoDeUso(List.of(deOtroComercio))
                    .ejecutar(consulta(List.of("naranja-x"), null, null));

            assertTrue(comparacion.resultados().stream().noneMatch(ResultadoComparacion::tieneBeneficio));
        }

        @Test
        @DisplayName("ids de medios repetidos se comparan una sola vez")
        void mediosRepetidos() {
            Comparacion comparacion = casoDeUso(List.of())
                    .ejecutar(consulta(List.of("naranja-x", "naranja-x", "mercado-pago"), null, null));

            assertEquals(2, comparacion.resultados().size());
        }
    }

    @Nested
    @DisplayName("valores por defecto")
    class ValoresPorDefecto {

        @Test
        @DisplayName("sin fecha usa la de hoy según el reloj")
        void sinFechaUsaHoy() {
            // El beneficio vale solo HOY: si el caso de uso usara otra fecha, no aplicaría.
            List<Beneficio> soloHoy = List.of(new BeneficioDescuento(vigenteSolo(NARANJA, HOY), new BigDecimal("10"), null));

            Comparacion comparacion = casoDeUso(soloHoy).ejecutar(consulta(List.of("naranja-x"), null, null));

            assertEquals(HOY, comparacion.compra().fecha());
            assertTrue(comparacion.mejorOpcion().orElseThrow().tieneBeneficio());
        }

        @Test
        @DisplayName("con fecha explícita usa esa fecha")
        void conFechaExplicita() {
            LocalDate manana = HOY.plusDays(1);
            List<Beneficio> soloHoy = List.of(new BeneficioDescuento(vigenteSolo(NARANJA, HOY), new BigDecimal("10"), null));

            Comparacion comparacion = casoDeUso(soloHoy).ejecutar(consulta(List.of("naranja-x"), manana, null));

            assertEquals(manana, comparacion.compra().fecha());
            assertTrue(comparacion.resultados().stream().noneMatch(ResultadoComparacion::tieneBeneficio));
        }

        @Test
        @DisplayName("sin tasa usa la tasa por defecto; con tasa, la de la consulta, y el ganador cambia")
        void tasaPorDefectoYExplicita() {
            List<Beneficio> beneficios = List.of(
                    new BeneficioDescuento(todoDiciembre(MERCADO_PAGO), new BigDecimal("10"), null),
                    new BeneficioCuotas(todoDiciembre(NARANJA), 6));
            CompararMediosDePago casoDeUso = casoDeUso(beneficios);
            List<String> ambos = List.of("naranja-x", "mercado-pago");

            Comparacion alCuatro = casoDeUso.ejecutar(consulta(ambos, null, null));
            Comparacion alUno = casoDeUso.ejecutar(consulta(ambos, null, TasaMensual.dePorcentaje("1")));

            assertEquals(TasaMensual.dePorcentaje("4"), alCuatro.tasaMensual());
            assertSame(NARANJA, alCuatro.mejorOpcion().orElseThrow().medioDePago());
            assertEquals(TasaMensual.dePorcentaje("1"), alUno.tasaMensual());
            assertSame(MERCADO_PAGO, alUno.mejorOpcion().orElseThrow().medioDePago());
        }
    }

    @Nested
    @DisplayName("suscripciones")
    class Suscripciones {

        /** 25% de Naranja X todo diciembre, solo con el Plan Turbo. */
        private final Beneficio conPlanTurbo = new BeneficioDescuento(new Condiciones("carrefour",
                Alcance.delMedio("naranja-x"), null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                null, "plan-turbo"), new BigDecimal("25"), null);

        private ResultadoComparacion naranjaCon(List<String> suscripciones) {
            return casoDeUso(List.of(conPlanTurbo)).ejecutar(new ConsultaDeComparacion(
                    "carrefour", SESENTA_MIL, List.of("naranja-x"), null, null, suscripciones))
                    .resultados().get(0);
        }

        @Test
        @DisplayName("con la suscripción declarada, la promo que la pide aplica")
        void conLaSuscripcion() {
            assertEquals(new BigDecimal("15000.00"), naranjaCon(List.of("plan-turbo")).ahorro());
        }

        @Test
        @DisplayName("sin suscripciones, o sin decir nada, la promo no aplica")
        void sinLaSuscripcion() {
            assertFalse(naranjaCon(List.of()).tieneBeneficio());
            assertFalse(naranjaCon(null).tieneBeneficio());
        }

        @Test
        @DisplayName("una suscripción repetida cuenta una vez")
        void repetida() {
            assertEquals(new BigDecimal("15000.00"), naranjaCon(List.of("plan-turbo", "plan-turbo")).ahorro());
        }
    }

    @Nested
    @DisplayName("consultas inválidas")
    class ConsultasInvalidas {

        @Test
        @DisplayName("informa juntos el comercio y todos los medios desconocidos")
        void informaTodosLosDesconocidos() {
            ConsultaDeComparacion conErrores = new ConsultaDeComparacion(
                    "jumbo", SESENTA_MIL, List.of("naranja-x", "uala", "brubank"), null, null);

            var excepcion = assertThrows(ConsultaInvalidaException.class,
                    () -> casoDeUso(List.of()).ejecutar(conErrores));

            assertEquals(List.of(
                    "comercio \"jumbo\" desconocido",
                    "medio de pago \"uala\" desconocido",
                    "medio de pago \"brubank\" desconocido"), excepcion.errores());
        }

        @Test
        @DisplayName("una suscripción desconocida es un error, junto con los demás, y no se ignora")
        void suscripcionDesconocida() {
            ConsultaDeComparacion conErrores = new ConsultaDeComparacion(
                    "carrefour", SESENTA_MIL, List.of("uala"), null, null, List.of("plan-trubo", "plan-turbo"));

            var excepcion = assertThrows(ConsultaInvalidaException.class,
                    () -> casoDeUso(List.of()).ejecutar(conErrores));

            assertEquals(List.of(
                    "medio de pago \"uala\" desconocido",
                    "suscripción \"plan-trubo\" desconocida"), excepcion.errores());
        }

        @Test
        @DisplayName("rechaza una consulta sin medios de pago")
        void sinMedios() {
            assertThrows(IllegalArgumentException.class,
                    () -> new ConsultaDeComparacion("carrefour", SESENTA_MIL, List.of(), null, null));
        }

        @Test
        @DisplayName("un monto no positivo lo rechaza el dominio, y llega como consulta inválida")
        void montoNoPositivo() {
            ConsultaDeComparacion montoCero = new ConsultaDeComparacion(
                    "carrefour", BigDecimal.ZERO, List.of("naranja-x"), null, null);

            var excepcion = assertThrows(ConsultaInvalidaException.class, () -> casoDeUso(List.of()).ejecutar(montoCero));
            assertEquals(List.of("el monto debe ser mayor a cero"), excepcion.errores());
        }
    }
}
