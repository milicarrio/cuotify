package com.cuotify.infraestructura.jpa;

import com.cuotify.dominio.Suscripcion;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** La fila de la tabla {@code suscripcion}. */
@Entity
@Table(name = "suscripcion")
class SuscripcionEntidad {

    @Id
    private String id;
    private String nombre;

    /** Para JPA. */
    protected SuscripcionEntidad() {
    }

    Suscripcion aDominio() {
        return new Suscripcion(id, nombre);
    }
}
