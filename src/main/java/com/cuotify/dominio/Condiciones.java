package com.cuotify.dominio;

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
 */
public record Condiciones(String comercioId,
                          Alcance alcance,
                          Set<DayOfWeek> diasAplicables,
                          LocalDate vigenciaDesde,
                          LocalDate vigenciaHasta) {

    public Condiciones {
        Objects.requireNonNull(comercioId, "el comercioId no puede ser null");
        Objects.requireNonNull(alcance, "el alcance no puede ser null");
        Objects.requireNonNull(vigenciaDesde, "la vigenciaDesde no puede ser null");
        Objects.requireNonNull(vigenciaHasta, "la vigenciaHasta no puede ser null");
        if (vigenciaHasta.isBefore(vigenciaDesde)) {
            throw new IllegalArgumentException("la vigenciaHasta no puede ser anterior a la vigenciaDesde");
        }

        // Copia defensiva: si quien construye modifica su Set después, no nos afecta.
        diasAplicables = (diasAplicables == null || diasAplicables.isEmpty())
                ? Collections.unmodifiableSet(EnumSet.allOf(DayOfWeek.class))
                : Collections.unmodifiableSet(EnumSet.copyOf(diasAplicables));
    }

    /** Indica si se cumplen las condiciones para la compra dada con el medio de pago dado. */
    public boolean aplicaA(Compra compra, MedioDePago medioDePago) {
        Objects.requireNonNull(compra, "la compra no puede ser null");
        Objects.requireNonNull(medioDePago, "el medio de pago no puede ser null");

        return alcance.incluye(medioDePago)
                && comercioId.equals(compra.comercio().id())
                && estaVigenteEl(compra.fecha())
                && diasAplicables.contains(compra.fecha().getDayOfWeek());
    }

    private boolean estaVigenteEl(LocalDate fecha) {
        return !fecha.isBefore(vigenciaDesde) && !fecha.isAfter(vigenciaHasta);
    }
}
