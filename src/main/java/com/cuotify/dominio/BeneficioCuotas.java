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
 * @param relevamiento   de dónde salió el dato y cuándo se chequeó
 */
public record BeneficioCuotas(Condiciones condiciones, int cantidadCuotas, Relevamiento relevamiento)
        implements Beneficio {

    public BeneficioCuotas {
        Objects.requireNonNull(condiciones, "las condiciones no pueden ser null");
        Objects.requireNonNull(relevamiento, "el relevamiento no puede ser null: si no hay datos, va SIN_DATOS");
        if (cantidadCuotas < 2) {
            throw new IllegalArgumentException("las cuotas sin interés tienen que ser al menos 2");
        }
    }

    /** Cuotas de las que no se sabe la fuente ni la fecha de relevamiento. */
    public BeneficioCuotas(Condiciones condiciones, int cantidadCuotas) {
        this(condiciones, cantidadCuotas, Relevamiento.SIN_DATOS);
    }
}
