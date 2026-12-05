package com.cuotify.infraestructura.jpa;

import com.cuotify.dominio.Comercio;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * La fila de la tabla {@code comercio}. Es una clase aparte del record
 * {@link Comercio} porque JPA necesita un constructor vacío y campos que pueda
 * completar por reflexión, y el dominio no tiene por qué adaptarse a eso.
 */
@Entity
@Table(name = "comercio")
class ComercioEntidad {

    @Id
    private String id;
    private String nombre;
    private String rubro;

    /** Para JPA. */
    protected ComercioEntidad() {
    }

    Comercio aDominio() {
        return new Comercio(id, nombre, rubro);
    }
}
