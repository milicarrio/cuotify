package com.cuotify.infraestructura.config;

import com.cuotify.infraestructura.csv.ArchivoCsvInvalidoException;
import com.cuotify.infraestructura.csv.LectorCsvBeneficios;
import com.cuotify.infraestructura.csv.LectorCsvComercios;
import com.cuotify.infraestructura.csv.LectorCsvMediosDePago;
import com.cuotify.infraestructura.csv.RepositorioDeBeneficiosEnMemoria;
import com.cuotify.infraestructura.csv.RepositorioDeComerciosEnMemoria;
import com.cuotify.infraestructura.csv.RepositorioDeMediosDePagoEnMemoria;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;

/**
 * Modo por defecto: los datos salen de los CSV indicados en
 * {@code application.properties} y se cargan en memoria. Alcanza con Java para
 * correr la aplicación, sin base de datos.
 *
 * <p>Si algún CSV tiene errores, la creación del bean falla y la aplicación no
 * arranca: es preferible a levantar con datos incompletos y recomendar mal.
 */
@Configuration
@Profile("!postgres")
class ConfiguracionCsv {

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
