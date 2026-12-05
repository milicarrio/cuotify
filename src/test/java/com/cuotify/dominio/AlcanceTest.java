package com.cuotify.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class AlcanceTest {

    private static final MedioDePago GALICIA_CREDITO_VISA =
            new MedioDePago("galicia-credito", "Galicia Crédito", TipoMedioDePago.TARJETA_CREDITO, "galicia", Red.VISA);
    private static final MedioDePago GALICIA_CREDITO_MASTER =
            new MedioDePago("galicia-master", "Galicia Mastercard", TipoMedioDePago.TARJETA_CREDITO, "galicia", Red.MASTERCARD);
    private static final MedioDePago GALICIA_DEBITO_VISA =
            new MedioDePago("galicia-debito", "Galicia Débito", TipoMedioDePago.TARJETA_DEBITO, "galicia", Red.VISA);
    private static final MedioDePago NARANJA_VISA =
            new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO, "naranja-x", Red.VISA);
    private static final MedioDePago MERCADO_PAGO =
            new MedioDePago("mercado-pago", "Mercado Pago", TipoMedioDePago.BILLETERA_VIRTUAL, "mercado-pago", null);

    @Nested
    @DisplayName("qué medios incluye")
    class QueIncluye {

        @Test
        @DisplayName("un medio puntual incluye solo ese medio")
        void medioPuntual() {
            Alcance soloMercadoPago = Alcance.delMedio("mercado-pago");

            assertTrue(soloMercadoPago.incluye(MERCADO_PAGO));
            assertFalse(soloMercadoPago.incluye(NARANJA_VISA));
        }

        @Test
        @DisplayName("un emisor incluye todos sus medios, de cualquier tipo y red")
        void todosLosDelEmisor() {
            Alcance delGalicia = Alcance.delEmisor("galicia");

            assertTrue(delGalicia.incluye(GALICIA_CREDITO_VISA));
            assertTrue(delGalicia.incluye(GALICIA_CREDITO_MASTER));
            assertTrue(delGalicia.incluye(GALICIA_DEBITO_VISA));
            assertFalse(delGalicia.incluye(NARANJA_VISA));
        }

        @Test
        @DisplayName("una red incluye las tarjetas de esa red de cualquier emisor, y ninguna billetera")
        void todasLasDeUnaRed() {
            Alcance visa = new Alcance(null, null, Red.VISA, null);

            assertTrue(visa.incluye(GALICIA_CREDITO_VISA));
            assertTrue(visa.incluye(NARANJA_VISA));
            assertFalse(visa.incluye(GALICIA_CREDITO_MASTER));
            assertFalse(visa.incluye(MERCADO_PAGO));
        }

        @Test
        @DisplayName("los criterios se combinan: crédito Visa del Galicia")
        void criteriosCombinados() {
            Alcance creditoVisaDelGalicia = new Alcance(null, "galicia", Red.VISA, TipoMedioDePago.TARJETA_CREDITO);

            assertTrue(creditoVisaDelGalicia.incluye(GALICIA_CREDITO_VISA));
            assertFalse(creditoVisaDelGalicia.incluye(GALICIA_CREDITO_MASTER), "otra red");
            assertFalse(creditoVisaDelGalicia.incluye(GALICIA_DEBITO_VISA), "otro tipo");
            assertFalse(creditoVisaDelGalicia.incluye(NARANJA_VISA), "otro emisor");
        }
    }

    @Nested
    @DisplayName("validaciones")
    class Validaciones {

        @Test
        @DisplayName("rechaza un alcance sin criterios, que aplicaría a cualquier medio")
        void sinCriterios() {
            var error = assertThrows(IllegalArgumentException.class, () -> new Alcance(null, null, null, null));
            assertEquals("el alcance tiene que indicar al menos un criterio", error.getMessage());
        }

        @Test
        @DisplayName("rechaza un medio puntual combinado con otros criterios")
        void medioPuntualConOtrosCriterios() {
            assertThrows(IllegalArgumentException.class, () -> new Alcance("galicia-debito", "galicia", null, null));
            assertThrows(IllegalArgumentException.class, () -> new Alcance("galicia-debito", null, Red.VISA, null));
            assertThrows(IllegalArgumentException.class,
                    () -> new Alcance("galicia-debito", null, null, TipoMedioDePago.TARJETA_DEBITO));
        }

        @Test
        @DisplayName("rechaza una red para billeteras, que no tienen red")
        void billeteraConRed() {
            assertThrows(IllegalArgumentException.class,
                    () -> new Alcance(null, null, Red.VISA, TipoMedioDePago.BILLETERA_VIRTUAL));
        }

        @Test
        @DisplayName("rechaza ids vacíos")
        void idsVacios() {
            assertThrows(IllegalArgumentException.class, () -> Alcance.delMedio(" "));
            assertThrows(IllegalArgumentException.class, () -> Alcance.delEmisor(""));
        }
    }
}
