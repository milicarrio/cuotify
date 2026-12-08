package com.cuotify.infraestructura.jpa;

import com.cuotify.dominio.Beneficio;
import com.cuotify.dominio.BeneficioDescuento;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;

/** Una fila de {@code beneficio} con {@code tipo = 'DESCUENTO'}. */
@Entity
@DiscriminatorValue("DESCUENTO")
class DescuentoEntidad extends BeneficioEntidad {

    private BigDecimal porcentaje;

    /** Null si el descuento no tiene tope. */
    private BigDecimal tope;

    /** Para JPA. */
    protected DescuentoEntidad() {
    }

    @Override
    Beneficio aDominio() {
        return new BeneficioDescuento(condiciones(), porcentaje, tope, relevamiento());
    }
}
