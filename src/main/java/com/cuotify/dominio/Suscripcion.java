package com.cuotify.dominio;

import java.util.Objects;

/**
 * Un plan pago al que se suscribe quien compra, y que habilita promos propias:
 * por ejemplo, el Plan Turbo de Naranja X. No es un medio de pago: es algo que
 * tiene la persona, por eso entra en la consulta y no en la {@link Compra}.
 *
 * @param id     identificador estable, por ejemplo "plan-turbo"
 * @param nombre nombre para mostrar, por ejemplo "Plan Turbo (Naranja X)"
 */
public record Suscripcion(String id, String nombre) {

    public Suscripcion {
        Objects.requireNonNull(id, "el id no puede ser null");
        Objects.requireNonNull(nombre, "el nombre no puede ser null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("el id no puede estar vacio");
        }
    }
}
