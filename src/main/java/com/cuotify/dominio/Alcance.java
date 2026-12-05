package com.cuotify.dominio;

import java.util.Objects;

/**
 * A qué medios de pago les aplica un beneficio. Cada criterio puede estar vacío
 * (null); el beneficio aplica a un medio que cumple <em>todos</em> los que están
 * completos. Así se escriben las promos como se publican:
 *
 * <ul>
 *   <li>"solo con Mercado Pago": {@code medioDePagoId = "mercado-pago"}</li>
 *   <li>"todas las del Galicia": {@code emisorId = "galicia"}</li>
 *   <li>"crédito Visa del Galicia": {@code emisorId = "galicia", red = VISA,
 *       tipo = TARJETA_CREDITO}</li>
 * </ul>
 *
 * <p>Es el patrón Specification: un objeto que responde si un medio de pago
 * cumple, y que se puede armar combinando criterios sin un caso por combinación.
 *
 * @param medioDePagoId un medio puntual; si está, no lleva otros criterios
 * @param emisorId      todos los medios de ese emisor
 * @param red           todas las tarjetas de esa red
 * @param tipo          todos los medios de ese tipo
 */
public record Alcance(String medioDePagoId, String emisorId, Red red, TipoMedioDePago tipo) {

    public Alcance {
        if (medioDePagoId == null && emisorId == null && red == null && tipo == null) {
            // Sin criterios, la promo aplicaría a cualquier medio de pago.
            throw new IllegalArgumentException("el alcance tiene que indicar al menos un criterio");
        }
        if (medioDePagoId != null && medioDePagoId.isBlank()) {
            throw new IllegalArgumentException("el medioDePagoId no puede estar vacio");
        }
        if (emisorId != null && emisorId.isBlank()) {
            throw new IllegalArgumentException("el emisorId no puede estar vacio");
        }
        if (medioDePagoId != null && (emisorId != null || red != null || tipo != null)) {
            // Con un medio puntual, los demás criterios sobran o contradicen al medio.
            throw new IllegalArgumentException("un alcance con un medio de pago puntual no lleva otros criterios");
        }
        if (red != null && tipo != null && !tipo.esTarjeta()) {
            throw new IllegalArgumentException("una billetera virtual no tiene red");
        }
    }

    /** Un solo medio de pago: el caso de las promos hasta ahora. */
    public static Alcance delMedio(String medioDePagoId) {
        return new Alcance(Objects.requireNonNull(medioDePagoId, "el medioDePagoId no puede ser null"),
                null, null, null);
    }

    /** Todos los medios de un emisor. */
    public static Alcance delEmisor(String emisorId) {
        return new Alcance(null, Objects.requireNonNull(emisorId, "el emisorId no puede ser null"), null, null);
    }

    /** Indica si el medio de pago cumple todos los criterios completos. */
    public boolean incluye(MedioDePago medio) {
        Objects.requireNonNull(medio, "el medio de pago no puede ser null");
        return (medioDePagoId == null || medioDePagoId.equals(medio.id()))
                && (emisorId == null || emisorId.equals(medio.emisorId()))
                && (red == null || red == medio.red())
                && (tipo == null || tipo == medio.tipo());
    }
}
