package com.cuotify.infraestructura.jpa;

import com.cuotify.dominio.Beneficio;
import com.cuotify.dominio.BeneficioCuotas;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Una fila de {@code beneficio} con {@code tipo = 'CUOTAS'}. */
@Entity
@DiscriminatorValue("CUOTAS")
class CuotasEntidad extends BeneficioEntidad {

    private Integer cuotas;

    /** Para JPA. */
    protected CuotasEntidad() {
    }

    @Override
    Beneficio aDominio() {
        return new BeneficioCuotas(condiciones(), cuotas, relevamiento());
    }
}
