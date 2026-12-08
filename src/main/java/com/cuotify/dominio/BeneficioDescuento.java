package com.cuotify.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Un descuento porcentual, con tope de reintegro opcional.
 *
 * @param condiciones         dónde y cuándo aplica
 * @param porcentajeDescuento porcentaje de descuento, entre 0 y 100
 * @param topeReintegro       máximo de pesos a reintegrar, o null si no tiene tope
 * @param relevamiento        de dónde salió el dato y cuándo se chequeó
 */
public record BeneficioDescuento(Condiciones condiciones,
                                 BigDecimal porcentajeDescuento,
                                 BigDecimal topeReintegro,
                                 Relevamiento relevamiento) implements Beneficio {

    private static final BigDecimal CIEN = new BigDecimal("100");

    public BeneficioDescuento {
        Objects.requireNonNull(condiciones, "las condiciones no pueden ser null");
        Objects.requireNonNull(relevamiento, "el relevamiento no puede ser null: si no hay datos, va SIN_DATOS");
        Objects.requireNonNull(porcentajeDescuento, "el porcentaje no puede ser null");
        if (porcentajeDescuento.signum() < 0 || porcentajeDescuento.compareTo(CIEN) > 0) {
            throw new IllegalArgumentException("el porcentaje de descuento debe estar entre 0 y 100");
        }
        if (topeReintegro != null) {
            if (topeReintegro.signum() < 0) {
                throw new IllegalArgumentException("el tope de reintegro no puede ser negativo");
            }
            // Misma escala que el descuento calculado, así los montos son consistentes.
            topeReintegro = topeReintegro.setScale(2, RoundingMode.HALF_UP);
        }
    }

    /** Un descuento del que no se sabe la fuente ni la fecha de relevamiento. */
    public BeneficioDescuento(Condiciones condiciones, BigDecimal porcentajeDescuento, BigDecimal topeReintegro) {
        this(condiciones, porcentajeDescuento, topeReintegro, Relevamiento.SIN_DATOS);
    }

    /** Indica si el descuento tiene un tope de reintegro. */
    public boolean tieneTope() {
        return topeReintegro != null;
    }

    /**
     * Calcula el descuento en pesos para un monto, cortándolo en el tope de
     * reintegro si lo hay. No verifica vigencia: eso lo hace {@link #aplicaA}.
     */
    public BigDecimal calcularDescuento(BigDecimal monto) {
        Objects.requireNonNull(monto, "el monto no puede ser null");

        BigDecimal descuento = monto
                .multiply(porcentajeDescuento)
                .divide(CIEN, 2, RoundingMode.HALF_UP);

        return tieneTope() ? descuento.min(topeReintegro) : descuento;
    }
}
