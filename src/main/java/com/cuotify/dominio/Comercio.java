package com.cuotify.dominio;

import java.util.Objects;

/**
 * Un comercio donde se puede comprar.
 *
 * @param id     identificador estable, por ejemplo "carrefour"
 * @param nombre nombre para mostrar, por ejemplo "Carrefour"
 * @param rubro  rubro comercial, por ejemplo "Supermercado"
 */
public record Comercio(String id, String nombre, String rubro) {

    public Comercio {
        Objects.requireNonNull(id, "el id no puede ser null");
        Objects.requireNonNull(nombre, "el nombre no puede ser null");
        Objects.requireNonNull(rubro, "el rubro no puede ser null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("el id no puede estar vacio");
        }
    }
}
