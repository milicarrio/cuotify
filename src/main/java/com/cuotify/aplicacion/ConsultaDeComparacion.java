package com.cuotify.aplicacion;

import com.cuotify.dominio.TasaMensual;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Lo que pide quien quiere comparar: dónde compra, cuánto, con qué medios cuenta,
 * y opcionalmente cuándo y con qué tasa.
 *
 * @param comercioId      id del comercio
 * @param monto           monto de la compra
 * @param mediosDePagoIds ids de los medios de pago del usuario, al menos uno
 * @param fecha           fecha de la compra, o null para usar hoy
 * @param tasa            tasa mensual, o null para usar la configurada por defecto
 */
public record ConsultaDeComparacion(String comercioId,
                                    BigDecimal monto,
                                    List<String> mediosDePagoIds,
                                    LocalDate fecha,
                                    TasaMensual tasa) {

    public ConsultaDeComparacion {
        Objects.requireNonNull(comercioId, "el comercioId no puede ser null");
        Objects.requireNonNull(monto, "el monto no puede ser null");
        Objects.requireNonNull(mediosDePagoIds, "los medios de pago no pueden ser null");
        mediosDePagoIds = List.copyOf(mediosDePagoIds);
        if (mediosDePagoIds.isEmpty()) {
            throw new IllegalArgumentException("hay que indicar al menos un medio de pago");
        }
    }
}
