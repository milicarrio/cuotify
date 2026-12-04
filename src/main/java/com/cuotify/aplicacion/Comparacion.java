package com.cuotify.aplicacion;

import com.cuotify.dominio.Compra;
import com.cuotify.dominio.ResultadoComparacion;
import com.cuotify.dominio.TasaMensual;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * La respuesta del caso de uso: la compra tal como se evaluó (con la fecha ya
 * resuelta), la tasa que se usó y los resultados del más conveniente al menos.
 */
public record Comparacion(Compra compra, TasaMensual tasaMensual, List<ResultadoComparacion> resultados) {

    public Comparacion {
        Objects.requireNonNull(compra, "la compra no puede ser null");
        Objects.requireNonNull(tasaMensual, "la tasa no puede ser null");
        resultados = List.copyOf(Objects.requireNonNull(resultados, "los resultados no pueden ser null"));
    }

    /** El medio de pago más conveniente. */
    public Optional<ResultadoComparacion> mejorOpcion() {
        return resultados.stream().findFirst();
    }
}
