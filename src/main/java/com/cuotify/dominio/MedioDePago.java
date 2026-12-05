package com.cuotify.dominio;

import java.util.Objects;

/**
 * Un medio de pago que el usuario tiene disponible (una tarjeta o una billetera).
 *
 * @param id       identificador estable, por ejemplo "galicia-debito"
 * @param nombre   nombre para mostrar, por ejemplo "Galicia Débito"
 * @param tipo     si es credito, debito o billetera virtual
 * @param emisorId quién lo emite, por id: un banco, una fintech o una billetera
 * @param red      la red de la tarjeta; null en una billetera
 */
public record MedioDePago(String id, String nombre, TipoMedioDePago tipo, String emisorId, Red red) {

    public MedioDePago {
        Objects.requireNonNull(id, "el id no puede ser null");
        Objects.requireNonNull(nombre, "el nombre no puede ser null");
        Objects.requireNonNull(tipo, "el tipo no puede ser null");
        Objects.requireNonNull(emisorId, "el emisorId no puede ser null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("el id no puede estar vacio");
        }
        if (emisorId.isBlank()) {
            throw new IllegalArgumentException("el emisorId no puede estar vacio");
        }
        if (tipo.esTarjeta() && red == null) {
            throw new IllegalArgumentException("una tarjeta tiene que tener red");
        }
        if (!tipo.esTarjeta() && red != null) {
            throw new IllegalArgumentException("una billetera virtual no tiene red");
        }
    }
}
