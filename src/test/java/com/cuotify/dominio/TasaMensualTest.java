package com.cuotify.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TasaMensualTest {

    @ParameterizedTest(name = "{0}% es {1}")
    @CsvSource({
            "4,    0.04",
            "4.5,  0.045",
            "0,    0",
            "100,  1.00"
    })
    @DisplayName("dePorcentaje convierte el porcentaje a fracción sin redondear")
    void dePorcentajeConvierteAFraccion(String porcentaje, String fraccionEsperada) {
        assertEquals(0, new BigDecimal(fraccionEsperada)
                .compareTo(TasaMensual.dePorcentaje(porcentaje).fraccion()));
    }

    @Test
    @DisplayName("rechaza una tasa negativa")
    void rechazaTasaNegativa() {
        assertThrows(IllegalArgumentException.class, () -> TasaMensual.dePorcentaje("-1"));
        assertThrows(IllegalArgumentException.class, () -> new TasaMensual(new BigDecimal("-0.01")));
    }

    @Test
    @DisplayName("rechaza null")
    void rechazaNull() {
        assertThrows(NullPointerException.class, () -> TasaMensual.dePorcentaje(null));
        assertThrows(NullPointerException.class, () -> new TasaMensual(null));
    }
}
