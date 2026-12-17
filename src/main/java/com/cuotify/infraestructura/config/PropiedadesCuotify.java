package com.cuotify.infraestructura.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * Las propiedades {@code cuotify.*} de {@code application.properties}, en un
 * record tipado: si falta una o tiene un tipo inválido, la app no arranca, en vez
 * de fallar recién cuando alguien la usa.
 *
 * @param tasaMensual porcentaje mensual por defecto para traer cuotas a valor presente
 * @param archivos    de dónde se leen los catálogos y los beneficios
 */
@ConfigurationProperties("cuotify")
public record PropiedadesCuotify(BigDecimal tasaMensual, Archivos archivos) {

    /**
     * Rutas como {@code classpath:...} o {@code file:...}. Son {@link Resource} y
     * no {@code Path} porque dentro del jar los recursos no son archivos sueltos.
     */
    public record Archivos(Resource comercios, Resource emisores, Resource mediosDePago,
                           Resource suscripciones, Resource beneficios) {
    }
}
