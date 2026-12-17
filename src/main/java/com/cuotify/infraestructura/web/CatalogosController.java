package com.cuotify.infraestructura.web;

import com.cuotify.aplicacion.Catalogos;
import com.cuotify.dominio.Emisor;
import com.cuotify.dominio.Suscripcion;
import com.cuotify.infraestructura.web.RespuestaComparacion.ComercioJson;
import com.cuotify.infraestructura.web.RespuestaComparacion.MedioDePagoJson;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Los catálogos, para que un cliente (por ejemplo, la página de prueba) arme sus
 * formularios: qué comercios hay, qué medios de pago y suscripciones se pueden
 * elegir, y el nombre de cada emisor.
 *
 * <p>Habla directo con {@link Catalogos}, sin un caso de uso en el medio: listar
 * no tiene reglas que orquestar, y una clase que solo pasa la llamada de largo
 * sería una capa vacía.
 */
@RestController
@Tag(name = "Catálogos", description = "Comercios, medios de pago, emisores y suscripciones disponibles")
public class CatalogosController {

    /** Orden alfabético en castellano: "Átomo" va con la A, y no después de la Z. */
    private static final Collator ALFABETICO = Collator.getInstance(Locale.of("es", "AR"));

    private final Catalogos catalogos;

    public CatalogosController(Catalogos catalogos) {
        this.catalogos = catalogos;
    }

    @GetMapping("/api/comercios")
    @Operation(summary = "Lista los comercios, por nombre")
    public List<ComercioJson> comercios() {
        return porNombre(catalogos.comercios().stream().map(ComercioJson::de).toList(), ComercioJson::nombre);
    }

    @GetMapping("/api/medios-de-pago")
    @Operation(summary = "Lista los medios de pago, por nombre")
    public List<MedioDePagoJson> mediosDePago() {
        return porNombre(catalogos.mediosDePago().stream().map(MedioDePagoJson::de).toList(), MedioDePagoJson::nombre);
    }

    @GetMapping("/api/emisores")
    @Operation(summary = "Lista los emisores (bancos, fintechs y billeteras), por nombre")
    public List<EmisorJson> emisores() {
        return porNombre(catalogos.emisores().stream().map(EmisorJson::de).toList(), EmisorJson::nombre);
    }

    @GetMapping("/api/suscripciones")
    @Operation(summary = "Lista las suscripciones (planes pagos que habilitan promos), por nombre")
    public List<SuscripcionJson> suscripciones() {
        return porNombre(catalogos.suscripciones().stream().map(SuscripcionJson::de).toList(), SuscripcionJson::nombre);
    }

    /** El orden es de presentación: se decide acá y sale igual con CSV o con la base. */
    private static <T> List<T> porNombre(List<T> elementos, Function<T, String> nombre) {
        return elementos.stream().sorted(Comparator.comparing(nombre, ALFABETICO)).toList();
    }

    public record EmisorJson(String id, String nombre) {
        static EmisorJson de(Emisor emisor) {
            return new EmisorJson(emisor.id(), emisor.nombre());
        }
    }

    public record SuscripcionJson(String id, String nombre) {
        static SuscripcionJson de(Suscripcion suscripcion) {
            return new SuscripcionJson(suscripcion.id(), suscripcion.nombre());
        }
    }
}
