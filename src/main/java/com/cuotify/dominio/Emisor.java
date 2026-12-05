package com.cuotify.dominio;

import java.util.Objects;

/**
 * La entidad que emite un medio de pago: un banco, una fintech o una billetera.
 * "Emisor" y no "banco" porque muchas promos las dan Naranja X o Mercado Pago, y
 * así todo medio de pago tiene uno.
 *
 * @param id     identificador estable, por ejemplo "galicia"
 * @param nombre nombre para mostrar, por ejemplo "Banco Galicia"
 */
public record Emisor(String id, String nombre) {

    public Emisor {
        Objects.requireNonNull(id, "el id no puede ser null");
        Objects.requireNonNull(nombre, "el nombre no puede ser null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("el id no puede estar vacio");
        }
    }
}
