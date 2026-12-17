package com.cuotify.infraestructura.web;

import com.cuotify.aplicacion.Comparacion;
import com.cuotify.dominio.Alcance;
import com.cuotify.dominio.Beneficio;
import com.cuotify.dominio.BeneficioCuotas;
import com.cuotify.dominio.BeneficioDescuento;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Condiciones;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.Relevamiento;
import com.cuotify.dominio.ResultadoComparacion;
import com.cuotify.dominio.TipoMedioDePago;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.DiscriminatorMapping;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * El JSON de respuesta. Son records propios de la capa web y no los del dominio:
 * así se puede cambiar el dominio sin romper a quien consume la API, y la API
 * muestra solo lo que tiene sentido afuera (por ejemplo, no repite el comercio de
 * cada beneficio, que ya está en la respuesta).
 *
 * @param tasaMensual porcentaje mensual usado, en la misma escala que el parámetro {@code tasa}
 * @param resultados  del más conveniente al menos conveniente
 */
public record RespuestaComparacion(ComercioJson comercio,
                                   BigDecimal monto,
                                   LocalDate fecha,
                                   @Schema(description = "Tasa mensual usada, en porcentaje (4 = 4%)", example = "4")
                                   BigDecimal tasaMensual,
                                   @Schema(description = "Del medio más conveniente al menos conveniente")
                                   List<ResultadoJson> resultados) {

    private static final String MINIMO =
            "Compra mínima en pesos para que el beneficio aplique, inclusive; null si no tiene";

    private static final String SUSCRIPCION =
            "Id de la suscripción que hay que tener para que el beneficio aplique; null si no pide ninguna";

    static RespuestaComparacion de(Comparacion comparacion) {
        var compra = comparacion.compra();
        return new RespuestaComparacion(
                ComercioJson.de(compra.comercio()),
                compra.monto(),
                compra.fecha(),
                sinCerosDeMas(comparacion.tasaMensual().fraccion().movePointRight(2)),
                comparacion.resultados().stream().map(ResultadoJson::de).toList());
    }

    /**
     * 4.00 → 4, 12.50 → 12.5. Así un porcentaje sale igual venga de un CSV ("20")
     * o de una columna NUMERIC(5,2) ("20.00"): la API no delata de dónde salen los
     * datos. El max evita que 10 quede como 1E+1 en el JSON.
     */
    static BigDecimal sinCerosDeMas(BigDecimal numero) {
        BigDecimal sinCeros = numero.stripTrailingZeros();
        return sinCeros.setScale(Math.max(sinCeros.scale(), 0));
    }

    public record ComercioJson(String id, String nombre, String rubro) {
        static ComercioJson de(Comercio comercio) {
            return new ComercioJson(comercio.id(), comercio.nombre(), comercio.rubro());
        }
    }

    public record MedioDePagoJson(String id,
                                  String nombre,
                                  TipoMedioDePago tipo,
                                  @Schema(description = "Quién lo emite: un banco, una fintech o una billetera",
                                          example = "galicia")
                                  String emisorId,
                                  @Schema(description = "La red de la tarjeta; null en una billetera")
                                  Red red) {
        static MedioDePagoJson de(MedioDePago medio) {
            return new MedioDePagoJson(medio.id(), medio.nombre(), medio.tipo(), medio.emisorId(), medio.red());
        }
    }

    /**
     * A qué medios de pago aplica un beneficio. Solo aparecen los criterios que
     * filtran: un criterio ausente vale para cualquiera. {@code {"emisorId":"galicia"}}
     * se lee "todas las del Galicia".
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "A qué medios aplica el beneficio. Solo aparecen los criterios que filtran: "
            + "un medio puntual, o una combinación de emisor, red y tipo de medio.",
            example = "{\"emisorId\": \"galicia\"}")
    public record AlcanceJson(String medioDePagoId, String emisorId, Red red, TipoMedioDePago tipoMedio) {
        static AlcanceJson de(Alcance alcance) {
            return new AlcanceJson(alcance.medioDePagoId(), alcance.emisorId(), alcance.red(), alcance.tipo());
        }
    }

    /**
     * De dónde salió el dato del beneficio y cuándo se chequeó. Solo aparecen los
     * datos que se conocen; si no se conoce ninguno, el beneficio no trae este objeto.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "De dónde salió el dato y cuándo se chequeó (no es la vigencia). "
            + "Solo aparecen los datos que se conocen.",
            example = "{\"fuente\": \"https://ejemplo.com/promos\", \"fecha\": \"2026-11-28\"}")
    public record RelevamientoJson(@Schema(description = "Texto o URL de donde salió el dato")
                                   String fuente,
                                   @Schema(description = "Cuándo se chequeó por última vez")
                                   LocalDate fecha) {
        /** Null si no hay ningún dato: así el beneficio no trae un objeto vacío. */
        static RelevamientoJson de(Relevamiento relevamiento) {
            return relevamiento.tieneDatos() ? new RelevamientoJson(relevamiento.fuente(), relevamiento.fecha()) : null;
        }
    }

    /**
     * @param ahorro            en pesos de hoy
     * @param costoEnPesosDeHoy lo que cuesta la compra con este medio, en pesos de hoy
     * @param beneficio         el que se usaría, o null si el medio no tiene ninguno
     */
    public record ResultadoJson(MedioDePagoJson medioDePago,
                                @Schema(description = "Ahorro en pesos de hoy", example = "9000.00")
                                BigDecimal ahorro,
                                @Schema(description = "Lo que cuesta la compra con este medio, en pesos de hoy",
                                        example = "51000.00")
                                BigDecimal costoEnPesosDeHoy,
                                @Schema(description = "El beneficio que se usaría; null si el medio no tiene ninguno vigente")
                                BeneficioJson beneficio) {
        static ResultadoJson de(ResultadoComparacion resultado) {
            return new ResultadoJson(
                    MedioDePagoJson.de(resultado.medioDePago()),
                    resultado.ahorro(),
                    resultado.costoEnPesosDeHoy(),
                    resultado.beneficioAplicado().map(BeneficioJson::de).orElse(null));
        }
    }

    /**
     * Cada tipo de beneficio con sus propios campos, y un campo {@code tipo} para
     * que quien consume sepa cuál es.
     */
    @JsonPropertyOrder("tipo")
    @Schema(description = "Un descuento o cuotas sin interés; el campo tipo dice cuál",
            oneOf = {DescuentoJson.class, CuotasJson.class},
            discriminatorProperty = "tipo",
            discriminatorMapping = {
                    @DiscriminatorMapping(value = "DESCUENTO", schema = DescuentoJson.class),
                    @DiscriminatorMapping(value = "CUOTAS", schema = CuotasJson.class)})
    public sealed interface BeneficioJson permits DescuentoJson, CuotasJson {

        /** Jackson toma los componentes del record; este método hay que marcarlo. */
        @JsonProperty("tipo")
        String tipo();

        AlcanceJson alcance();

        BigDecimal montoMinimo();

        String suscripcionRequerida();

        RelevamientoJson relevamiento();

        /** Tercer switch exhaustivo sobre Beneficio: un tipo nuevo no compila hasta tener su JSON. */
        static BeneficioJson de(Beneficio beneficio) {
            Condiciones condiciones = beneficio.condiciones();
            AlcanceJson alcance = AlcanceJson.de(condiciones.alcance());
            BigDecimal minimo = condiciones.montoMinimo() == null ? null : sinCerosDeMas(condiciones.montoMinimo());
            String suscripcion = condiciones.suscripcionRequerida();
            RelevamientoJson relevamiento = RelevamientoJson.de(beneficio.relevamiento());
            return switch (beneficio) {
                case BeneficioDescuento descuento -> new DescuentoJson(
                        sinCerosDeMas(descuento.porcentajeDescuento()), descuento.topeReintegro(), alcance,
                        minimo, suscripcion, relevamiento);
                case BeneficioCuotas cuotas -> new CuotasJson(cuotas.cantidadCuotas(), alcance, minimo, suscripcion,
                        relevamiento);
            };
        }
    }

    /** @param tope tope de reintegro en pesos, o null si no tiene */
    public record DescuentoJson(@Schema(description = "Porcentaje de descuento", example = "15")
                                BigDecimal porcentaje,
                                @Schema(description = "Tope de reintegro en pesos; null si no tiene", example = "6000")
                                BigDecimal tope,
                                AlcanceJson alcance,
                                @Schema(description = MINIMO, example = "20000")
                                BigDecimal montoMinimo,
                                @Schema(description = SUSCRIPCION, example = "plan-turbo")
                                String suscripcionRequerida,
                                @JsonInclude(JsonInclude.Include.NON_NULL)
                                RelevamientoJson relevamiento) implements BeneficioJson {
        @Override
        @Schema(allowableValues = "DESCUENTO", example = "DESCUENTO")
        public String tipo() {
            return "DESCUENTO";
        }
    }

    public record CuotasJson(@Schema(description = "Cantidad de cuotas sin interés", example = "6")
                             int cuotas,
                             AlcanceJson alcance,
                             @Schema(description = MINIMO, example = "20000")
                             BigDecimal montoMinimo,
                             @Schema(description = SUSCRIPCION, example = "plan-turbo")
                             String suscripcionRequerida,
                             @JsonInclude(JsonInclude.Include.NON_NULL)
                             RelevamientoJson relevamiento) implements BeneficioJson {
        @Override
        @Schema(allowableValues = "CUOTAS", example = "CUOTAS")
        public String tipo() {
            return "CUOTAS";
        }
    }
}
