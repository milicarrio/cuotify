package com.cuotify.aplicacion;

import com.cuotify.dominio.Beneficio;
import java.util.List;

/**
 * De dónde salen los beneficios. El caso de uso solo conoce esta interfaz; hoy la
 * implementa un CSV cargado en memoria y mañana PostgreSQL, sin que el caso de
 * uso cambie.
 */
@FunctionalInterface
public interface RepositorioDeBeneficios {

    /** Todos los beneficios del comercio, de cualquier medio y vigencia; lista vacía si no hay. */
    List<Beneficio> delComercio(String comercioId);
}
