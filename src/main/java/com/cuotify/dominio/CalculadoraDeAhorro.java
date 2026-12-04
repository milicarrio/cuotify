package com.cuotify.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Lleva cualquier beneficio a una sola escala: cuántos pesos de hoy ahorra.
 *
 * <p>Un descuento ahorra plata hoy. Las cuotas sin interés no bajan el precio,
 * pero permiten pagar más tarde, y la plata futura vale menos que la de hoy.
 * Para compararlos, las cuotas se traen a valor presente con una tasa mensual.
 *
 * <p>Supuesto: pagar de contado es pagar hoy, y la primera cuota se paga a un mes.
 */
public final class CalculadoraDeAhorro {

    /** Decimales de los cálculos intermedios; el resultado final va a 2. */
    private static final int ESCALA_INTERMEDIA = 10;

    private final TasaMensual tasa;

    public CalculadoraDeAhorro(TasaMensual tasa) {
        this.tasa = Objects.requireNonNull(tasa, "la tasa no puede ser null");
    }

    /**
     * Cuántos pesos de hoy ahorra el beneficio sobre el monto dado, comparado con
     * pagar todo de contado sin beneficio. No verifica vigencia.
     */
    public BigDecimal ahorroEnPesosDeHoy(Beneficio beneficio, BigDecimal monto) {
        Objects.requireNonNull(beneficio, "el beneficio no puede ser null");
        validarMonto(monto);

        // Switch exhaustivo: no hay default porque Beneficio es sealed. Si se agrega
        // un tipo nuevo, esto deja de compilar hasta que se lo contemple.
        return switch (beneficio) {
            case BeneficioDescuento descuento -> descuento.calcularDescuento(monto);
            case BeneficioCuotas cuotas -> monto
                    .subtract(valorPresenteDeCuotas(cuotas, monto))
                    .setScale(2, RoundingMode.HALF_UP);
        };
    }

    /**
     * Valor de hoy de pagar el monto en cuotas iguales, la primera a un mes:
     * la suma de cada cuota dividida por (1 + tasa) elevado al mes en que se paga.
     */
    public BigDecimal valorPresenteDeCuotas(BeneficioCuotas cuotas, BigDecimal monto) {
        Objects.requireNonNull(cuotas, "las cuotas no pueden ser null");
        validarMonto(monto);

        int n = cuotas.cantidadCuotas();
        BigDecimal cuota = monto.divide(BigDecimal.valueOf(n), ESCALA_INTERMEDIA, RoundingMode.HALF_UP);
        BigDecimal unoMasTasa = BigDecimal.ONE.add(tasa.fraccion());

        BigDecimal valorPresente = BigDecimal.ZERO;
        for (int mes = 1; mes <= n; mes++) {
            valorPresente = valorPresente.add(
                    cuota.divide(unoMasTasa.pow(mes), ESCALA_INTERMEDIA, RoundingMode.HALF_UP));
        }
        return valorPresente.setScale(2, RoundingMode.HALF_UP);
    }

    private static void validarMonto(BigDecimal monto) {
        Objects.requireNonNull(monto, "el monto no puede ser null");
        if (monto.signum() <= 0) {
            throw new IllegalArgumentException("el monto debe ser mayor a cero");
        }
    }
}
