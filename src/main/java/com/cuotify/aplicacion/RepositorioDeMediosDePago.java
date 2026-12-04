package com.cuotify.aplicacion;

import com.cuotify.dominio.MedioDePago;
import java.util.Optional;

/** Catálogo de medios de pago. Ver {@link RepositorioDeBeneficios}. */
@FunctionalInterface
public interface RepositorioDeMediosDePago {

    Optional<MedioDePago> buscarPorId(String id);
}
