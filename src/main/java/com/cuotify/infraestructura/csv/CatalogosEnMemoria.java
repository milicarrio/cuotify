package com.cuotify.infraestructura.csv;

import com.cuotify.aplicacion.Catalogos;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Emisor;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Suscripcion;
import java.util.List;
import java.util.Objects;

/**
 * Los catálogos leídos de los CSV. Es un record porque sus métodos de acceso son
 * justo los de {@link Catalogos}: implementar la interfaz no requiere nada más.
 */
public record CatalogosEnMemoria(List<Comercio> comercios,
                                 List<MedioDePago> mediosDePago,
                                 List<Emisor> emisores,
                                 List<Suscripcion> suscripciones) implements Catalogos {

    public CatalogosEnMemoria {
        comercios = List.copyOf(Objects.requireNonNull(comercios, "los comercios no pueden ser null"));
        mediosDePago = List.copyOf(Objects.requireNonNull(mediosDePago, "los medios no pueden ser null"));
        emisores = List.copyOf(Objects.requireNonNull(emisores, "los emisores no pueden ser null"));
        suscripciones = List.copyOf(Objects.requireNonNull(suscripciones, "las suscripciones no pueden ser null"));
    }
}
