package com.cuotify.infraestructura.csv;

import com.cuotify.aplicacion.RepositorioDeComercios;
import com.cuotify.dominio.Comercio;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Catálogo de comercios cargado una vez, indexado por id. */
public final class RepositorioDeComerciosEnMemoria implements RepositorioDeComercios {

    private final Map<String, Comercio> porId = new HashMap<>();

    /** @throws IllegalArgumentException si hay ids repetidos */
    public RepositorioDeComerciosEnMemoria(List<Comercio> comercios) {
        Objects.requireNonNull(comercios, "los comercios no pueden ser null");
        for (Comercio comercio : comercios) {
            if (porId.putIfAbsent(comercio.id(), comercio) != null) {
                throw new IllegalArgumentException("comercio con id repetido: \"" + comercio.id() + "\"");
            }
        }
    }

    @Override
    public Optional<Comercio> buscarPorId(String id) {
        return Optional.ofNullable(porId.get(id));
    }

    /** Ids del catálogo, para validar las referencias de los beneficios al cargarlos. */
    public Set<String> ids() {
        return Set.copyOf(porId.keySet());
    }
}
