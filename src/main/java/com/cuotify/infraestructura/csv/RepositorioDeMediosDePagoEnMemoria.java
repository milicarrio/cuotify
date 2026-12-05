package com.cuotify.infraestructura.csv;

import com.cuotify.aplicacion.RepositorioDeMediosDePago;
import com.cuotify.dominio.MedioDePago;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Catálogo de medios de pago cargado una vez, indexado por id. */
public final class RepositorioDeMediosDePagoEnMemoria implements RepositorioDeMediosDePago {

    private final Map<String, MedioDePago> porId = new HashMap<>();

    /** @throws IllegalArgumentException si hay ids repetidos */
    public RepositorioDeMediosDePagoEnMemoria(List<MedioDePago> medios) {
        Objects.requireNonNull(medios, "los medios de pago no pueden ser null");
        for (MedioDePago medio : medios) {
            if (porId.putIfAbsent(medio.id(), medio) != null) {
                throw new IllegalArgumentException("medio de pago con id repetido: \"" + medio.id() + "\"");
            }
        }
    }

    @Override
    public Optional<MedioDePago> buscarPorId(String id) {
        return Optional.ofNullable(porId.get(id));
    }

    /** Ids del catálogo, para validar las referencias de los beneficios al cargarlos. */
    public Set<String> ids() {
        return Set.copyOf(porId.keySet());
    }
}
