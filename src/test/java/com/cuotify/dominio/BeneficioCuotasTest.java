package com.cuotify.dominio;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BeneficioCuotasTest {

    private static final Condiciones CONDICIONES = new Condiciones("carrefour", Alcance.delMedio("naranja-x"), null,
            LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

    @ParameterizedTest(name = "rechaza {0} cuotas")
    @ValueSource(ints = {-3, 0, 1})
    @DisplayName("rechaza menos de 2 cuotas")
    void rechazaMenosDeDosCuotas(int cantidad) {
        assertThrows(IllegalArgumentException.class, () -> new BeneficioCuotas(CONDICIONES, cantidad));
    }

    @Test
    @DisplayName("acepta 2 cuotas, el mínimo")
    void aceptaDosCuotas() {
        assertDoesNotThrow(() -> new BeneficioCuotas(CONDICIONES, 2));
    }

    @Test
    @DisplayName("rechaza condiciones null")
    void rechazaCondicionesNull() {
        assertThrows(NullPointerException.class, () -> new BeneficioCuotas(null, 6));
    }

    @Test
    @DisplayName("aplicaA delega en las condiciones")
    void aplicaADelegaEnLasCondiciones() {
        BeneficioCuotas seisCuotas = new BeneficioCuotas(CONDICIONES, 6);
        MedioDePago naranja = new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO, "naranja-x", Red.VISA);
        Comercio carrefour = new Comercio("carrefour", "Carrefour", "Supermercado");

        assertTrue(seisCuotas.aplicaA(new Compra(carrefour, BigDecimal.TEN, LocalDate.of(2026, 12, 9)), naranja));
        assertFalse(seisCuotas.aplicaA(new Compra(carrefour, BigDecimal.TEN, LocalDate.of(2027, 1, 9)), naranja));
    }
}
