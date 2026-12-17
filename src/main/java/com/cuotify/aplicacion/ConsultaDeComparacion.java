package com.cuotify.aplicacion;

import com.cuotify.dominio.TasaMensual;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Lo que pide quien quiere comparar: dónde compra, cuánto, con qué medios cuenta,
 * y opcionalmente cuándo, con qué tasa y con qué suscripciones.
 *
 * @param comercioId        id del comercio
 * @param monto             monto de la compra
 * @param mediosDePagoIds   ids de los medios de pago del usuario, al menos uno
 * @param fecha             fecha de la compra, o null para usar hoy
 * @param tasa              tasa mensual, o null para usar la configurada por defecto
 * @param suscripcionesIds  ids de las suscripciones del usuario; null o vacía si no tiene
 */
public record ConsultaDeComparacion(String comercioId,
                                    BigDecimal monto,
                                    List<String> mediosDePagoIds,
                                    LocalDate fecha,
                                    TasaMensual tasa,
                                    List<String> suscripcionesIds) {

    public ConsultaDeComparacion {
        Objects.requireNonNull(comercioId, "el comercioId no puede ser null");
        Objects.requireNonNull(monto, "el monto no puede ser null");
        Objects.requireNonNull(mediosDePagoIds, "los medios de pago no pueden ser null");
        mediosDePagoIds = List.copyOf(mediosDePagoIds);
        if (mediosDePagoIds.isEmpty()) {
            throw new IllegalArgumentException("hay que indicar al menos un medio de pago");
        }
        suscripcionesIds = suscripcionesIds == null ? List.of() : List.copyOf(suscripcionesIds);
    }

    /** Consulta de alguien sin suscripciones. */
    public ConsultaDeComparacion(String comercioId, BigDecimal monto, List<String> mediosDePagoIds,
                                 LocalDate fecha, TasaMensual tasa) {
        this(comercioId, monto, mediosDePagoIds, fecha, tasa, List.of());
    }
}
