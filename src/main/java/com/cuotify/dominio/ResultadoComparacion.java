package com.cuotify.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Optional;

/**
 * Cuánto conviene pagar una compra con un medio de pago puntual.
 *
 * <p>Todo está en una sola escala: pesos de hoy. Un descuento ahorra plata hoy;
 * unas cuotas sin interés ahorran lo que vale pagar más tarde, traído a valor
 * presente (ver {@link CalculadoraDeAhorro}).
 *
 * @param medioDePago medio de pago evaluado
 * @param monto       monto de la compra, antes de beneficios
 * @param beneficio   beneficio que se usaría, o null si el medio no tiene ninguno aplicable
 * @param ahorro      ahorro en pesos de hoy; entre 0 y el monto
 */
public record ResultadoComparacion(MedioDePago medioDePago,
                                   BigDecimal monto,
                                   Beneficio beneficio,
                                   BigDecimal ahorro) {

    public ResultadoComparacion {
        Objects.requireNonNull(medioDePago, "el medio de pago no puede ser null");
        Objects.requireNonNull(monto, "el monto no puede ser null");
        Objects.requireNonNull(ahorro, "el ahorro no puede ser null");
        if (ahorro.signum() < 0) {
            throw new IllegalArgumentException("el ahorro no puede ser negativo");
        }
        if (ahorro.compareTo(monto) > 0) {
            throw new IllegalArgumentException("el ahorro no puede superar el monto");
        }
        if (beneficio == null && ahorro.signum() != 0) {
            throw new IllegalArgumentException("sin beneficio no puede haber ahorro");
        }
    }

    /** Resultado de un medio de pago que no tiene ningún beneficio aplicable. */
    public static ResultadoComparacion sinBeneficio(MedioDePago medioDePago, BigDecimal monto) {
        return new ResultadoComparacion(medioDePago, monto, null, BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY));
    }

    /** Lo que cuesta la compra con este medio, medido en pesos de hoy. */
    public BigDecimal costoEnPesosDeHoy() {
        return monto.subtract(ahorro);
    }

    /** El beneficio que se usaría, si hay alguno. */
    public Optional<Beneficio> beneficioAplicado() {
        return Optional.ofNullable(beneficio);
    }

    /** Indica si este medio de pago efectivamente ahorra algo. */
    public boolean tieneBeneficio() {
        return beneficio != null && ahorro.signum() > 0;
    }
}
