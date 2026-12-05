package com.cuotify.infraestructura.web;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import org.springframework.context.annotation.Configuration;

/**
 * Los datos generales de la documentación OpenAPI. springdoc arma el resto
 * leyendo los controladores: la documentación sale del código y no se desactualiza.
 *
 * <ul>
 *   <li>{@code /swagger-ui.html}: la página para leer y probar la API.</li>
 *   <li>{@code /v3/api-docs}: el contrato en JSON, para herramientas (Postman,
 *       generadores de clientes).</li>
 * </ul>
 *
 * <p>Queda prendido siempre porque es un proyecto de portafolio. En un producto
 * real se suele apagar en producción ({@code springdoc.swagger-ui.enabled=false}).
 */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Cuotify API",
        version = "0.1.0",
        description = "Comparador de beneficios de tarjetas y billeteras en Córdoba: "
                + "con cuál de mis medios de pago me conviene pagar.",
        license = @License(name = "MIT", url = "https://github.com/milicarrio/cuotify/blob/main/LICENSE")))
class DocumentacionApi {
}
