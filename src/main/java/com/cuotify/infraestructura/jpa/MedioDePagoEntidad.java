package com.cuotify.infraestructura.jpa;

import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.TipoMedioDePago;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** La fila de la tabla {@code medio_de_pago}. */
@Entity
@Table(name = "medio_de_pago")
class MedioDePagoEntidad {

    @Id
    private String id;
    private String nombre;

    /** STRING guarda "TARJETA_CREDITO"; ORDINAL guardaría un número que cambia si se reordena el enum. */
    @Enumerated(EnumType.STRING)
    private TipoMedioDePago tipo;

    private String emisorId;

    @Enumerated(EnumType.STRING)
    private Red red;

    /** Para JPA. */
    protected MedioDePagoEntidad() {
    }

    MedioDePago aDominio() {
        return new MedioDePago(id, nombre, tipo, emisorId, red);
    }
}
