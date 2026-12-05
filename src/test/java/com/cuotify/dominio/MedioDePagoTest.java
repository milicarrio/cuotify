package com.cuotify.dominio;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MedioDePagoTest {

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = TipoMedioDePago.class, names = {"TARJETA_CREDITO", "TARJETA_DEBITO"})
    @DisplayName("una tarjeta tiene que tener red")
    void tarjetaSinRed(TipoMedioDePago tarjeta) {
        var error = assertThrows(IllegalArgumentException.class,
                () -> new MedioDePago("galicia", "Galicia", tarjeta, "galicia", null));
        assertEquals("una tarjeta tiene que tener red", error.getMessage());
    }

    @Test
    @DisplayName("una billetera virtual no tiene red")
    void billeteraConRed() {
        assertThrows(IllegalArgumentException.class, () -> new MedioDePago(
                "mercado-pago", "Mercado Pago", TipoMedioDePago.BILLETERA_VIRTUAL, "mercado-pago", Red.VISA));
        assertDoesNotThrow(() -> new MedioDePago(
                "mercado-pago", "Mercado Pago", TipoMedioDePago.BILLETERA_VIRTUAL, "mercado-pago", null));
    }

    @Test
    @DisplayName("todo medio tiene emisor")
    void sinEmisor() {
        assertThrows(NullPointerException.class,
                () -> new MedioDePago("galicia", "Galicia", TipoMedioDePago.TARJETA_DEBITO, null, Red.VISA));
        assertThrows(IllegalArgumentException.class,
                () -> new MedioDePago("galicia", "Galicia", TipoMedioDePago.TARJETA_DEBITO, " ", Red.VISA));
    }
}
