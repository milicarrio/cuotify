package com.cuotify.infraestructura.config;

import com.cuotify.aplicacion.CompararMediosDePago;
import com.cuotify.aplicacion.RepositorioDeBeneficios;
import com.cuotify.aplicacion.RepositorioDeComercios;
import com.cuotify.aplicacion.RepositorioDeMediosDePago;
import com.cuotify.aplicacion.RepositorioDeSuscripciones;
import com.cuotify.dominio.TasaMensual;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Arma el caso de uso. Los repositorios los aporta otra configuración según de
 * dónde salgan los datos: {@link ConfiguracionCsv} por defecto, o la de JPA con
 * el perfil {@code postgres}. Este archivo no cambia entre una y otra.
 *
 * <p>El caso de uso no tiene anotaciones de Spring: se construye acá con
 * {@code new}, igual que en sus tests.
 */
@Configuration
@EnableConfigurationProperties(PropiedadesCuotify.class)
public class ConfiguracionCuotify {

    /**
     * "Hoy" se calcula en hora de Córdoba aunque el servidor esté en otra zona:
     * un servidor en UTC pasaría al día siguiente a las 21 h de acá, y una promo
     * de miércoles dejaría de aplicarse antes de tiempo.
     */
    static final ZoneId ZONA_CORDOBA = ZoneId.of("America/Argentina/Cordoba");

    @Bean
    Clock reloj() {
        return Clock.system(ZONA_CORDOBA);
    }

    @Bean
    CompararMediosDePago compararMediosDePago(RepositorioDeComercios comercios,
                                              RepositorioDeMediosDePago medios,
                                              RepositorioDeBeneficios beneficios,
                                              RepositorioDeSuscripciones suscripciones,
                                              PropiedadesCuotify propiedades,
                                              Clock reloj) {
        TasaMensual tasaPorDefecto = TasaMensual.dePorcentaje(propiedades.tasaMensual().toPlainString());
        return new CompararMediosDePago(comercios, medios, beneficios, suscripciones, tasaPorDefecto, reloj);
    }
}
