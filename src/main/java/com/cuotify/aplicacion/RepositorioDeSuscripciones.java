package com.cuotify.aplicacion;

import com.cuotify.dominio.Suscripcion;
import java.util.Optional;

/** Catálogo de suscripciones. Ver {@link RepositorioDeBeneficios}. */
@FunctionalInterface
public interface RepositorioDeSuscripciones {

    Optional<Suscripcion> buscarPorId(String id);
}
