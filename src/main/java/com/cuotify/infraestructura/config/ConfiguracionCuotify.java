package com.cuotify.infraestructura.config;

import com.cuotify.aplicacion.CompararMediosDePago;
import com.cuotify.aplicacion.RepositorioDeBeneficios;
import com.cuotify.aplicacion.RepositorioDeComercios;
import com.cuotify.aplicacion.RepositorioDeMediosDePago;
import com.cuotify.dominio.TasaMensual;
import com.cuotify.infraestructura.csv.ArchivoCsvInvalidoException;
import com.cuotify.infraestructura.csv.LectorCsvBeneficios;
import com.cuotify.infraestructura.csv.LectorCsvComercios;
import com.cuotify.infraestructura.csv.LectorCsvMediosDePago;
import com.cuotify.infraestructura.csv.RepositorioDeBeneficiosEnMemoria;
import com.cuotify.infraestructura.csv.RepositorioDeComerciosEnMemoria;
import com.cuotify.infraestructura.csv.RepositorioDeMediosDePagoEnMemoria;
import java.io.IOException;
import java.io.Reader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

/**
 * Arma la aplicación: lee los CSV, crea los repositorios y el caso de uso.
 *
 * <p>Es el único lugar donde se decide qué implementación usa cada interfaz.
 * El caso de uso no tiene anotaciones de Spring: se construye acá con
 * {@code new}, igual que en sus tests. Cuando llegue PostgreSQL, cambian estos
 * {@code @Bean} y nada más.
 *
 * <p>Si algún CSV tiene errores, la creación del bean falla y la aplicación no
 * arranca: es preferible a levantar con datos incompletos y recomendar mal.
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
    RepositorioDeComerciosEnMemoria repositorioDeComercios(PropiedadesCuotify propiedades) {
        Resource archivo = propiedades.archivos().comercios();
        return new RepositorioDeComerciosEnMemoria(leer(archivo, reader -> new LectorCsvComercios().leer(reader)));
    }

    @Bean
    RepositorioDeMediosDePagoEnMemoria repositorioDeMediosDePago(PropiedadesCuotify propiedades) {
        Resource archivo = propiedades.archivos().mediosDePago();
        return new RepositorioDeMediosDePagoEnMemoria(leer(archivo, reader -> new LectorCsvMediosDePago().leer(reader)));
    }

    /** Los beneficios se cargan después de los catálogos, para validar a qué apuntan. */
    @Bean
    RepositorioDeBeneficiosEnMemoria repositorioDeBeneficios(PropiedadesCuotify propiedades,
                                                             RepositorioDeComerciosEnMemoria comercios,
                                                             RepositorioDeMediosDePagoEnMemoria medios) {
        var lector = new LectorCsvBeneficios(comercios.ids(), medios.ids());
        return new RepositorioDeBeneficiosEnMemoria(leer(propiedades.archivos().beneficios(), lector::leer));
    }

    @Bean
    CompararMediosDePago compararMediosDePago(RepositorioDeComercios comercios,
                                              RepositorioDeMediosDePago medios,
                                              RepositorioDeBeneficios beneficios,
                                              PropiedadesCuotify propiedades,
                                              Clock reloj) {
        TasaMensual tasaPorDefecto = TasaMensual.dePorcentaje(propiedades.tasaMensual().toPlainString());
        return new CompararMediosDePago(comercios, medios, beneficios, tasaPorDefecto, reloj);
    }

    @FunctionalInterface
    private interface Lectura<T> {
        T leer(Reader reader) throws IOException;
    }

    /**
     * Lee un recurso con el lector indicado. Si falla, el mensaje dice qué archivo
     * era: los errores del lector traen el número de línea pero no el nombre.
     */
    private static <T> T leer(Resource archivo, Lectura<T> lectura) {
        try (Reader reader = new InputStreamReader(archivo.getInputStream(), StandardCharsets.UTF_8)) {
            return lectura.leer(reader);
        } catch (ArchivoCsvInvalidoException e) {
            throw new IllegalStateException(archivo.getDescription() + ": " + e.getMessage(), e);
        } catch (IOException e) {
            throw new IllegalStateException("no se pudo leer " + archivo.getDescription(), e);
        }
    }
}
