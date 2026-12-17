package com.cuotify.infraestructura.web;

import com.cuotify.aplicacion.CompararMediosDePago;
import com.cuotify.aplicacion.ConsultaDeComparacion;
import com.cuotify.aplicacion.ConsultaInvalidaException;
import com.cuotify.dominio.TasaMensual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/comparaciones?comercio=carrefour&monto=60000&medios=naranja-x,mercado-pago}
 *
 * <p>Opcionales: {@code fecha} (aaaa-mm-dd, por defecto hoy), {@code tasa}
 * (porcentaje mensual, por defecto el configurado) y {@code suscripciones} (las
 * que tiene quien consulta, por defecto ninguna).
 *
 * <p>Es GET porque consultar no cambia nada en el servidor: la misma URL da la
 * misma respuesta, se puede guardar como link y se puede cachear.
 *
 * <p>El controlador solo traduce HTTP a la consulta del caso de uso y el
 * resultado a JSON. No decide nada.
 *
 * <p>Las anotaciones de OpenAPI ({@code @Operation}, {@code @Parameter},
 * {@code @ApiResponse}) no cambian el comportamiento: describen el contrato de la
 * API para la documentación que se ve en {@code /swagger-ui.html}.
 */
@RestController
@Tag(name = "Comparaciones", description = "Con cuál de mis medios de pago me conviene pagar")
public class ComparacionController {

    // Copiados de respuestas reales: el ejemplo de la documentación tiene que ser lo que la API devuelve.
    private static final String EJEMPLO_IDS_DESCONOCIDOS = """
            {
              "title": "Consulta inválida",
              "status": 400,
              "detail": "comercio \\"jumbo\\" desconocido; medio de pago \\"uala\\" desconocido",
              "errores": [
                "comercio \\"jumbo\\" desconocido",
                "medio de pago \\"uala\\" desconocido"
              ]
            }""";

    private static final String EJEMPLO_FALTA_PARAMETRO = """
            {
              "title": "Consulta inválida",
              "status": 400,
              "detail": "falta el parámetro medios"
            }""";

    private final CompararMediosDePago compararMediosDePago;

    public ComparacionController(CompararMediosDePago compararMediosDePago) {
        this.compararMediosDePago = compararMediosDePago;
    }

    @GetMapping("/api/comparaciones")
    @Operation(
            summary = "Compara medios de pago para una compra",
            description = """
                    Para una compra en un comercio, ordena los medios de pago indicados del \
                    más conveniente al menos conveniente.

                    Los descuentos y las cuotas sin interés se comparan en **pesos de hoy**: \
                    las cuotas se traen a valor presente con la tasa mensual. Si un medio tiene \
                    varios beneficios vigentes, se usa el de mayor ahorro; no se acumulan.""")
    @ApiResponse(responseCode = "200", description = "La comparación, del medio más conveniente al menos conveniente",
            content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = RespuestaComparacion.class)))
    // Sin schema a propósito: el de ProblemDetail que genera springdoc muestra un campo
    // "properties" que en el JSON real no existe (Spring lo aplana). Los ejemplos sí son fieles.
    @ApiResponse(responseCode = "400",
            description = "Consulta inválida, en formato ProblemDetail (RFC 9457): comercio o medio de pago "
                    + "desconocido, suscripción desconocida, monto no positivo, falta un parámetro o tiene un formato incorrecto. "
                    + "Si hay ids desconocidos, `errores` los lista todos juntos.",
            content = @Content(mediaType = "application/problem+json", examples = {
                    @ExampleObject(name = "ids desconocidos", value = EJEMPLO_IDS_DESCONOCIDOS),
                    @ExampleObject(name = "falta un parámetro", value = EJEMPLO_FALTA_PARAMETRO)}))
    public RespuestaComparacion comparar(
            @Parameter(description = "Id del comercio", example = "carrefour")
            @RequestParam String comercio,

            @Parameter(description = "Monto de la compra en pesos, con punto decimal", example = "60000")
            @RequestParam BigDecimal monto,

            @Parameter(description = "Ids de los medios de pago a comparar: separados por coma o repitiendo el parámetro",
                    // Un arreglo JSON y no "a,b,c": el parámetro es una lista, y Swagger UI
                    // solo precarga el formulario si el ejemplo tiene la misma forma.
                    example = "[\"galicia\", \"naranja-x\", \"mercado-pago\"]")
            @RequestParam List<String> medios,

            @Parameter(description = "Fecha de la compra (aaaa-mm-dd). Por defecto, hoy en Córdoba. "
                    + "Los datos de ejemplo son de diciembre de 2026; el 9 es miércoles.",
                    example = "2026-12-09")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,

            @Parameter(description = "Tasa mensual en porcentaje (4 = 4%) para traer las cuotas a pesos de hoy. "
                    + "Por defecto, la configurada.")
            @RequestParam(required = false) BigDecimal tasa,

            @Parameter(description = "Ids de las suscripciones que tiene quien consulta (ver /api/suscripciones): "
                    + "las promos que piden una solo aplican si está acá. Por defecto, ninguna.",
                    example = "[\"plan-turbo\"]")
            @RequestParam(required = false) List<String> suscripciones) {

        return RespuestaComparacion.de(compararMediosDePago.ejecutar(
                consulta(comercio, monto, medios, fecha, tasa, suscripciones)));
    }

    /**
     * Arma la consulta con lo que mandó el usuario. Si un constructor la rechaza
     * (tasa negativa, lista de medios vacía), el error es del usuario: se informa
     * como consulta inválida. Se traduce solo acá, y no cualquier
     * IllegalArgumentException, para no disfrazar de 400 un error de programación.
     */
    private static ConsultaDeComparacion consulta(String comercio, BigDecimal monto, List<String> medios,
                                                  LocalDate fecha, BigDecimal tasa, List<String> suscripciones) {
        try {
            return new ConsultaDeComparacion(comercio, monto, medios, fecha,
                    tasa == null ? null : TasaMensual.dePorcentaje(tasa.toPlainString()), suscripciones);
        } catch (IllegalArgumentException e) {
            throw new ConsultaInvalidaException(List.of(e.getMessage()));
        }
    }
}
