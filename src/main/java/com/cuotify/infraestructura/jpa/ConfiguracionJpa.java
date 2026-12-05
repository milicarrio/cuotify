package com.cuotify.infraestructura.jpa;

import com.cuotify.aplicacion.RepositorioDeBeneficios;
import com.cuotify.aplicacion.RepositorioDeComercios;
import com.cuotify.aplicacion.RepositorioDeMediosDePago;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Con el perfil {@code postgres}, los repositorios de la aplicación leen de la
 * base. Cada adaptador es una lambda: traduce la interfaz de {@code aplicacion}
 * al repositorio de Spring Data y convierte las entidades al dominio.
 *
 * <p>El caso de uso es el mismo que con CSV: no sabe cuál de las dos
 * implementaciones recibe.
 */
@Configuration
@Profile("postgres")
@EnableJpaRepositories(considerNestedRepositories = true)
class ConfiguracionJpa {

    @Bean
    RepositorioDeComercios repositorioDeComercios(SpringDataRepositorios.Comercios comercios) {
        return id -> comercios.findById(id).map(ComercioEntidad::aDominio);
    }

    @Bean
    RepositorioDeMediosDePago repositorioDeMediosDePago(SpringDataRepositorios.MediosDePago medios) {
        return id -> medios.findById(id).map(MedioDePagoEntidad::aDominio);
    }

    @Bean
    RepositorioDeBeneficios repositorioDeBeneficios(SpringDataRepositorios.Beneficios beneficios) {
        return comercioId -> beneficios.findByComercioId(comercioId).stream()
                .map(BeneficioEntidad::aDominio)
                .toList();
    }
}
