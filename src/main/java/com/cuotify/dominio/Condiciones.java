package com.cuotify.dominio;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Cuándo y dónde se puede usar un beneficio: comercio, medios de pago, días de la
 * semana y vigencia. Es común a todos los tipos de beneficio, por eso vive aparte
 * y cada beneficio la compone en vez de repetir estos campos.
 *
 * @param comercioId     comercio donde aplica
 * @param alcance        a qué medios de pago aplica: uno puntual, los de un emisor, etc.
 * @param diasAplicables días de la semana en que aplica; vacío o null significa todos
 * @param vigenciaDesde  primer día de vigencia, inclusive
 * @param vigenciaHasta  último día de vigencia, inclusive
 * @param montoMinimo    monto mínimo de la compra para que aplique, inclusive; null si no tiene
 * @param suscripcionRequerida id de la suscripción que hay que tener (por ejemplo,
 *                       un plan pago del emisor); null si no pide ninguna
 */
public record Condiciones(String comercioId,
                          Alcance alcance,
                          Set<DayOfWeek> diasAplicables,
                          LocalDate vigenciaDesde,
                          LocalDate vigenciaHasta,
                          BigDecimal montoMinimo,
                          String suscripcionRequerida) {

    public Condiciones {
        Objects.requireNonNull(comercioId, "el comercioId no puede ser null");
        Objects.requireNonNull(alcance, "el alcance no puede ser null");
        Objects.requireNonNull(vigenciaDesde, "la vigenciaDesde no puede ser null");
        Objects.requireNonNull(vigenciaHasta, "la vigenciaHasta no puede ser null");
        if (vigenciaHasta.isBefore(vigenciaDesde)) {
            throw new IllegalArgumentException("la vigenciaHasta no puede ser anterior a la vigenciaDesde");
        }
        if (montoMinimo != null && montoMinimo.signum() < 0) {
            throw new IllegalArgumentException("el monto mínimo de compra no puede ser negativo");
        }
        if (suscripcionRequerida != null && suscripcionRequerida.isBlank()) {
            throw new IllegalArgumentException(
                    "la suscripción requerida no puede estar en blanco: si no pide ninguna, va null");
        }

        // Copia defensiva: si quien construye modifica su Set después, no nos afecta.
        diasAplicables = (diasAplicables == null || diasAplicables.isEmpty())
                ? Collections.unmodifiableSet(EnumSet.allOf(DayOfWeek.class))
                : Collections.unmodifiableSet(EnumSet.copyOf(diasAplicables));
    }

    /** Condiciones que no piden suscripción. */
    public Condiciones(String comercioId, Alcance alcance, Set<DayOfWeek> diasAplicables,
                       LocalDate vigenciaDesde, LocalDate vigenciaHasta, BigDecimal montoMinimo) {
        this(comercioId, alcance, diasAplicables, vigenciaDesde, vigenciaHasta, montoMinimo, null);
    }

    /** Condiciones sin monto mínimo de compra ni suscripción. */
    public Condiciones(String comercioId, Alcance alcance, Set<DayOfWeek> diasAplicables,
                       LocalDate vigenciaDesde, LocalDate vigenciaHasta) {
        this(comercioId, alcance, diasAplicables, vigenciaDesde, vigenciaHasta, null, null);
    }

    /** Como {@link #aplicaA(Compra, MedioDePago, Set)}, para quien no tiene ninguna suscripción. */
    public boolean aplicaA(Compra compra, MedioDePago medioDePago) {
        return aplicaA(compra, medioDePago, Set.of());
    }

    /**
     * Indica si se cumplen las condiciones para la compra dada, con el medio de pago
     * dado, para alguien con las suscripciones dadas.
     *
     * <p>Las suscripciones van aparte de la compra: son de quien compra, no de la
     * compra. Lo mismo que los medios de pago, las declara el usuario.
     */
    public boolean aplicaA(Compra compra, MedioDePago medioDePago, Set<String> suscripciones) {
        Objects.requireNonNull(compra, "la compra no puede ser null");
        Objects.requireNonNull(medioDePago, "el medio de pago no puede ser null");
        Objects.requireNonNull(suscripciones, "las suscripciones no pueden ser null: si no hay, va vacío");

        return alcance.incluye(medioDePago)
                && comercioId.equals(compra.comercio().id())
                && estaVigenteEl(compra.fecha())
                && diasAplicables.contains(compra.fecha().getDayOfWeek())
                && alcanzaElMinimo(compra.monto())
                && tieneLaSuscripcion(suscripciones);
    }

    private boolean tieneLaSuscripcion(Set<String> suscripciones) {
        return suscripcionRequerida == null || suscripciones.contains(suscripcionRequerida);
    }

    private boolean estaVigenteEl(LocalDate fecha) {
        return !fecha.isBefore(vigenciaDesde) && !fecha.isAfter(vigenciaHasta);
    }

    /** compareTo y no equals: para BigDecimal, 10000 y 10000.00 son distintos con equals. */
    private boolean alcanzaElMinimo(BigDecimal monto) {
        return montoMinimo == null || monto.compareTo(montoMinimo) >= 0;
    }
}
