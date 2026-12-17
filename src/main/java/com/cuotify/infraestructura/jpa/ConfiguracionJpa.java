package com.cuotify.infraestructura.jpa;

import com.cuotify.aplicacion.Catalogos;
import com.cuotify.aplicacion.RepositorioDeBeneficios;
import com.cuotify.aplicacion.RepositorioDeComercios;
import com.cuotify.aplicacion.RepositorioDeMediosDePago;
import com.cuotify.aplicacion.RepositorioDeSuscripciones;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Emisor;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Suscripcion;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Con el perfil {@code postgres}, los repositorios de la aplicación leen de la
 * base. Cada adaptador traduce la interfaz de {@code aplicacion} al repositorio
 * de Spring Data y convierte las entidades al dominio; si la interfaz tiene un
 * solo método, alcanza con una lambda.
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
    RepositorioDeSuscripciones repositorioDeSuscripciones(SpringDataRepositorios.Suscripciones suscripciones) {
        return id -> suscripciones.findById(id).map(SuscripcionEntidad::aDominio);
    }

    @Bean
    RepositorioDeBeneficios repositorioDeBeneficios(SpringDataRepositorios.Beneficios beneficios) {
        return comercioId -> beneficios.findByComercioId(comercioId).stream()
                .map(BeneficioEntidad::aDominio)
                .toList();
    }

    /** Varios métodos: no entra en una lambda, va como clase anónima. */
    @Bean
    Catalogos catalogos(SpringDataRepositorios.Comercios comercios,
                        SpringDataRepositorios.MediosDePago medios,
                        SpringDataRepositorios.Emisores emisores,
                        SpringDataRepositorios.Suscripciones suscripciones) {
        return new Catalogos() {
            @Override
            public List<Comercio> comercios() {
                return comercios.findAll().stream().map(ComercioEntidad::aDominio).toList();
            }

            @Override
            public List<MedioDePago> mediosDePago() {
                return medios.findAll().stream().map(MedioDePagoEntidad::aDominio).toList();
            }

            @Override
            public List<Emisor> emisores() {
                return emisores.findAll().stream().map(EmisorEntidad::aDominio).toList();
            }

            @Override
            public List<Suscripcion> suscripciones() {
                return suscripciones.findAll().stream().map(SuscripcionEntidad::aDominio).toList();
            }
        };
    }
}
