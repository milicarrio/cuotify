package com.cuotify.infraestructura.jpa;

import com.cuotify.dominio.Emisor;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** La fila de la tabla {@code emisor}. */
@Entity
@Table(name = "emisor")
class EmisorEntidad {

    @Id
    private String id;
    private String nombre;

    /** Para JPA. */
    protected EmisorEntidad() {
    }

    Emisor aDominio() {
        return new Emisor(id, nombre);
    }
}
