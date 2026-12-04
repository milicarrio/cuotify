package com.cuotify.dominio;

import java.util.Objects;

/**
 * Cuotas sin interés: el monto se divide en partes iguales que se pagan una por mes.
 *
 * <p>No descuenta nada en el precio; su ventaja es pagar más tarde. Cuánto vale
 * esa ventaja depende de una tasa, y por eso el cálculo vive en
 * {@link CalculadoraDeAhorro} y no acá.
 *
 * @param condiciones    dónde y cuándo aplica
 * @param cantidadCuotas cantidad de cuotas, al menos 2
 */
public record BeneficioCuotas(Condiciones condiciones, int cantidadCuotas) implements Beneficio {

    public BeneficioCuotas {
        Objects.requireNonNull(condiciones, "las condiciones no pueden ser null");
        if (cantidadCuotas < 2) {
            throw new IllegalArgumentException("las cuotas sin interés tienen que ser al menos 2");
        }
    }
}
