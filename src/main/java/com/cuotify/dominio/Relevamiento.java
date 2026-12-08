package com.cuotify.dominio;

import java.time.LocalDate;

/**
 * De dónde salió el dato de un beneficio y cuándo se chequeó. Es distinto de la
 * vigencia: la vigencia dice cuándo se puede usar la promo; el relevamiento, qué
 * tan confiable es la información que tenemos de ella.
 *
 * <p>No interviene en ningún cálculo: es información para quien lee el resultado.
 * Por eso vive aparte de {@link Condiciones}, que decide si un beneficio aplica.
 *
 * <p>Los dos datos son opcionales. Un beneficio sin ellos usa {@link #SIN_DATOS}
 * en lugar de null, así nadie tiene que preguntar si el relevamiento existe.
 *
 * @param fuente texto o URL de donde salió el dato, o null si no se sabe
 * @param fecha  cuándo se chequeó por última vez, o null si no se sabe
 */
public record Relevamiento(String fuente, LocalDate fecha) {

    public static final Relevamiento SIN_DATOS = new Relevamiento(null, null);

    public Relevamiento {
        if (fuente != null && fuente.isBlank()) {
            throw new IllegalArgumentException("la fuente no puede estar en blanco: si no se sabe, va vacía");
        }
    }

    /** Indica si se sabe al menos la fuente o la fecha. */
    public boolean tieneDatos() {
        return fuente != null || fecha != null;
    }
}
