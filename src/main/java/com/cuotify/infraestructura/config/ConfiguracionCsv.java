package com.cuotify.infraestructura.config;

import com.cuotify.aplicacion.RepositorioDeSuscripciones;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Emisor;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Suscripcion;
import com.cuotify.infraestructura.csv.ArchivoCsvInvalidoException;
import com.cuotify.infraestructura.csv.CatalogosEnMemoria;
import com.cuotify.infraestructura.csv.LectorCsvBeneficios;
import com.cuotify.infraestructura.csv.LectorCsvComercios;
import com.cuotify.infraestructura.csv.LectorCsvEmisores;
import com.cuotify.infraestructura.csv.LectorCsvMediosDePago;
import com.cuotify.infraestructura.csv.LectorCsvSuscripciones;
import com.cuotify.infraestructura.csv.RepositorioDeBeneficiosEnMemoria;
import com.cuotify.infraestructura.csv.RepositorioDeComerciosEnMemoria;
import com.cuotify.infraestructura.csv.RepositorioDeMediosDePagoEnMemoria;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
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

    /**
     * Los catálogos, leídos una sola vez. Los emisores van primero porque
     * los medios de pago apuntan a ellos y se valida al leer.
     */
    @Bean
    CatalogosEnMemoria catalogos(PropiedadesCuotify propiedades) {
        var archivos = propiedades.archivos();
        List<Emisor> emisores = leer(archivos.emisores(), reader -> new LectorCsvEmisores().leer(reader));
        List<Comercio> comercios = leer(archivos.comercios(), reader -> new LectorCsvComercios().leer(reader));
        List<MedioDePago> medios = leer(archivos.mediosDePago(), new LectorCsvMediosDePago(ids(emisores, Emisor::id))::leer);
        List<Suscripcion> suscripciones = leer(archivos.suscripciones(), reader -> new LectorCsvSuscripciones().leer(reader));
        return new CatalogosEnMemoria(comercios, medios, emisores, suscripciones);
    }

    @Bean
    RepositorioDeComerciosEnMemoria repositorioDeComercios(CatalogosEnMemoria catalogos) {
        return new RepositorioDeComerciosEnMemoria(catalogos.comercios());
    }

    @Bean
    RepositorioDeMediosDePagoEnMemoria repositorioDeMediosDePago(CatalogosEnMemoria catalogos) {
        return new RepositorioDeMediosDePagoEnMemoria(catalogos.mediosDePago());
    }

    /** Son pocas y solo se buscan por id: alcanza con recorrer la lista, sin clase aparte. */
    @Bean
    RepositorioDeSuscripciones repositorioDeSuscripciones(CatalogosEnMemoria catalogos) {
        return id -> catalogos.suscripciones().stream()
                .filter(suscripcion -> suscripcion.id().equals(id))
                .findFirst();
    }

    /** Los beneficios se cargan después de los catálogos, para validar a qué apuntan. */
    @Bean
    RepositorioDeBeneficiosEnMemoria repositorioDeBeneficios(PropiedadesCuotify propiedades,
                                                             CatalogosEnMemoria catalogos) {
        var lector = new LectorCsvBeneficios(
                ids(catalogos.comercios(), Comercio::id),
                ids(catalogos.mediosDePago(), MedioDePago::id),
                ids(catalogos.emisores(), Emisor::id),
                ids(catalogos.suscripciones(), Suscripcion::id));
        return new RepositorioDeBeneficiosEnMemoria(leer(propiedades.archivos().beneficios(), lector::leer));
    }

    private static <T> Set<String> ids(List<T> elementos, Function<T, String> id) {
        return elementos.stream().map(id).collect(Collectors.toUnmodifiableSet());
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
