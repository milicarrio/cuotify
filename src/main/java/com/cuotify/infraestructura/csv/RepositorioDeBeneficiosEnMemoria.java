package com.cuotify.infraestructura.csv;

import com.cuotify.aplicacion.RepositorioDeBeneficios;
import com.cuotify.dominio.Beneficio;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Beneficios cargados una vez (por ejemplo, desde un CSV) y agrupados por comercio. */
public final class RepositorioDeBeneficiosEnMemoria implements RepositorioDeBeneficios {

    private final Map<String, List<Beneficio>> porComercio;

    public RepositorioDeBeneficiosEnMemoria(List<Beneficio> beneficios) {
        Objects.requireNonNull(beneficios, "los beneficios no pueden ser null");
        this.porComercio = beneficios.stream()
                .collect(Collectors.groupingBy(
                        beneficio -> beneficio.condiciones().comercioId(),
                        Collectors.toUnmodifiableList()));
    }

    @Override
    public List<Beneficio> delComercio(String comercioId) {
        return porComercio.getOrDefault(comercioId, List.of());
    }
}
