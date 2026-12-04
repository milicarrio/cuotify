package com.cuotify.dominio;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Tasa de interés mensual con la que se trae plata futura a valor de hoy.
 *
 * <p>Se guarda como fracción (4% es 0.04). Para no confundir escalas, conviene
 * crearla con {@link #dePorcentaje}, que usa la misma convención 0-100 que el
 * porcentaje de descuento.
 *
 * @param fraccion la tasa como fracción, no negativa
 */
public record TasaMensual(BigDecimal fraccion) {

    public TasaMensual {
        Objects.requireNonNull(fraccion, "la tasa no puede ser null");
        if (fraccion.signum() < 0) {
            throw new IllegalArgumentException("la tasa mensual no puede ser negativa");
        }
    }

    /** Crea la tasa a partir de un porcentaje: {@code dePorcentaje("4")} es 4% mensual. */
    public static TasaMensual dePorcentaje(String porcentaje) {
        Objects.requireNonNull(porcentaje, "el porcentaje no puede ser null");
        // movePointLeft es exacto, a diferencia de dividir por 100 con un redondeo.
        return new TasaMensual(new BigDecimal(porcentaje).movePointLeft(2));
    }
}
