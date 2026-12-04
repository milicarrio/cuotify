package com.cuotify.dominio;

import java.util.Objects;

/**
 * Un medio de pago que el usuario tiene disponible (una tarjeta o una billetera).
 *
 * @param id     identificador estable, por ejemplo "naranja-x-credito"
 * @param nombre nombre para mostrar, por ejemplo "Naranja X Credito"
 * @param tipo   si es credito, debito o billetera virtual
 */
public record MedioDePago(String id, String nombre, TipoMedioDePago tipo) {

    public MedioDePago {
        Objects.requireNonNull(id, "el id no puede ser null");
        Objects.requireNonNull(nombre, "el nombre no puede ser null");
        Objects.requireNonNull(tipo, "el tipo no puede ser null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("el id no puede estar vacio");
        }
    }
}
