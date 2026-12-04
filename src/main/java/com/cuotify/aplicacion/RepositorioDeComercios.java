package com.cuotify.aplicacion;

import com.cuotify.dominio.Comercio;
import java.util.Optional;

/** Catálogo de comercios. Ver {@link RepositorioDeBeneficios}. */
@FunctionalInterface
public interface RepositorioDeComercios {

    Optional<Comercio> buscarPorId(String id);
}
