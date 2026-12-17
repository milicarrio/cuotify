package com.cuotify.dominio;

import java.util.Set;

/**
 * Un beneficio de un medio de pago en un comercio.
 *
 * <p>Es una jerarquía cerrada: solo existen los tipos listados en {@code permits}.
 * Gracias a eso, un {@code switch} sobre un {@code Beneficio} puede ser exhaustivo
 * sin rama {@code default}, y si se agrega un tipo nuevo el compilador marca cada
 * lugar que no lo contempla (ver {@link CalculadoraDeAhorro}).
 */
public sealed interface Beneficio permits BeneficioDescuento, BeneficioCuotas {

    /** Comercio, medio de pago, días y vigencia en que el beneficio se puede usar. */
    Condiciones condiciones();

    /** De dónde salió el dato y cuándo se chequeó; {@link Relevamiento#SIN_DATOS} si no se sabe. */
    Relevamiento relevamiento();

    /** Indica si este beneficio se puede usar en la compra dada con el medio de pago dado. */
    default boolean aplicaA(Compra compra, MedioDePago medioDePago) {
        return condiciones().aplicaA(compra, medioDePago);
    }

    /** Como el anterior, para alguien con las suscripciones dadas. */
    default boolean aplicaA(Compra compra, MedioDePago medioDePago, Set<String> suscripciones) {
        return condiciones().aplicaA(compra, medioDePago, suscripciones);
    }
}
