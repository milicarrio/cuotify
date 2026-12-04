package com.cuotify.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * La compra que el usuario quiere hacer: donde, cuanto y cuando.
 *
 * @param comercio comercio elegido
 * @param monto    monto a pagar, antes de descuentos
 * @param fecha    fecha de la compra, define el dia de semana y la vigencia
 */
public record Compra(Comercio comercio, BigDecimal monto, LocalDate fecha) {

    public Compra {
        Objects.requireNonNull(comercio, "el comercio no puede ser null");
        Objects.requireNonNull(monto, "el monto no puede ser null");
        Objects.requireNonNull(fecha, "la fecha no puede ser null");
        if (monto.signum() <= 0) {
            throw new IllegalArgumentException("el monto debe ser mayor a cero");
        }
    }
}
