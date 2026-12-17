package com.cuotify.infraestructura.jpa;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositorios de Spring Data: interfaces sin implementación que Spring completa
 * al arrancar. Se usan solo dentro de este paquete; el resto de la aplicación
 * ve las interfaces de {@code aplicacion}, implementadas por los adaptadores.
 */
final class SpringDataRepositorios {

    private SpringDataRepositorios() {
    }

    interface Comercios extends JpaRepository<ComercioEntidad, String> {
    }

    interface MediosDePago extends JpaRepository<MedioDePagoEntidad, String> {
    }

    interface Emisores extends JpaRepository<EmisorEntidad, String> {
    }

    interface Suscripciones extends JpaRepository<SuscripcionEntidad, String> {
    }

    interface Beneficios extends JpaRepository<BeneficioEntidad, Long> {

        /**
         * Spring Data arma la consulta a partir del nombre del método.
         *
         * <p>El {@code @EntityGraph} trae los días en la misma consulta. Sin él,
         * JPA haría una consulta por los beneficios y después una más por los días
         * de cada uno: el problema "N+1", que con 50 beneficios son 51 consultas.
         */
        @EntityGraph(attributePaths = "dias")
        List<BeneficioEntidad> findByComercioId(String comercioId);
    }
}
