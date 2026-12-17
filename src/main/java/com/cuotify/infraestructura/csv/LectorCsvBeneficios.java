package com.cuotify.infraestructura.csv;

import static com.cuotify.infraestructura.csv.LectorCsv.conocido;
import static com.cuotify.infraestructura.csv.LectorCsv.decimal;
import static com.cuotify.infraestructura.csv.LectorCsv.entero;
import static com.cuotify.infraestructura.csv.LectorCsv.enumerado;
import static com.cuotify.infraestructura.csv.LectorCsv.obligatorio;
import static com.cuotify.infraestructura.csv.LectorCsv.vacio;

import com.cuotify.dominio.Alcance;
import com.cuotify.dominio.Beneficio;
import com.cuotify.dominio.BeneficioCuotas;
import com.cuotify.dominio.BeneficioDescuento;
import com.cuotify.dominio.Condiciones;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.Relevamiento;
import com.cuotify.dominio.TipoMedioDePago;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Lee beneficios desde un CSV con este formato:
 *
 * <pre>
 * tipo,comercio_id,medio_de_pago_id,emisor_id,red,tipo_medio,porcentaje,tope,cuotas,dias,desde,hasta,fuente,relevado,minimo,suscripcion
 * DESCUENTO,carrefour,naranja-x,,,,30,6000,,MIE|VIE,01/12/2026,31/12/2026,https://ejemplo.com/promos,28/11/2026,20000,
 * CUOTAS,carrefour,,galicia,VISA,TARJETA_CREDITO,,,6,,01/12/2026,31/12/2026,,,,plan-turbo
 * </pre>
 *
 * <ul>
 *   <li>{@code tipo} es el discriminador: DESCUENTO o CUOTAS. Las columnas que no
 *       corresponden al tipo tienen que quedar vacías.</li>
 *   <li>A qué medios aplica ({@link Alcance}): un {@code medio_de_pago_id} puntual,
 *       o una combinación de {@code emisor_id}, {@code red} y {@code tipo_medio}.
 *       Las vacías no filtran; tiene que haber al menos una completa.</li>
 *   <li>{@code dias}: LUN, MAR, MIE, JUE, VIE, SAB, DOM separados por {@code |};
 *       vacío significa todos los días.</li>
 *   <li>{@code fuente} (texto o URL, sin comas) y {@code relevado} (cuándo se
 *       chequeó el dato) son opcionales ({@link Relevamiento}).</li>
 *   <li>{@code minimo}: monto mínimo de la compra para que aplique, inclusive;
 *       vacío si no tiene.</li>
 *   <li>{@code suscripcion}: id de la suscripción que hay que tener para que
 *       aplique (por ejemplo, un plan pago del emisor); vacío si no pide ninguna.</li>
 *   <li>Las columnas {@code fuente}, {@code relevado}, {@code minimo} y
 *       {@code suscripcion} también son opcionales en el encabezado, en ese orden:
 *       un archivo que termina en {@code hasta}, {@code relevado} o {@code minimo}
 *       carga igual.</li>
 *   <li>Fechas en dd/mm/aaaa, con dos dígitos para día y mes.</li>
 *   <li>Decimales con punto.</li>
 * </ul>
 *
 * <p>Las reglas comunes a todos los CSV (encabezado, comentarios, todo o nada)
 * están en {@link LectorCsv}. Las reglas de negocio (porcentaje entre 0 y 100,
 * vigencia no invertida, etc.) no se repiten acá: las validan los constructores
 * del dominio, y este lector solo les agrega el número de línea.
 */
public final class LectorCsvBeneficios {

    static final String ENCABEZADO =
            "tipo,comercio_id,medio_de_pago_id,emisor_id,red,tipo_medio,porcentaje,tope,cuotas,dias,desde,hasta";

    /**
     * Al final, y opcionales: los archivos anteriores a estas columnas siguen
     * cargando. Una columna nueva se agrega siempre al final de esta lista.
     */
    static final String COLUMNAS_OPCIONALES = "fuente,relevado,minimo,suscripcion";

    /**
     * Dos reglas distintas, de dos lugares distintos:
     * <ul>
     *   <li>"dd" y "MM" (dos letras) exigen exactamente dos dígitos: 1/12/2026 se
     *       rechaza a propósito, para que haya un solo formato.</li>
     *   <li>STRICT rechaza fechas inexistentes como 31/02 en vez de corregirlas en
     *       silencio. Con STRICT el año va como "uuuu": "yyyy" exigiría indicar la era.</li>
     * </ul>
     */
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private static final Map<String, DayOfWeek> DIAS = Map.of(
            "LUN", DayOfWeek.MONDAY,
            "MAR", DayOfWeek.TUESDAY,
            "MIE", DayOfWeek.WEDNESDAY,
            "JUE", DayOfWeek.THURSDAY,
            "VIE", DayOfWeek.FRIDAY,
            "SAB", DayOfWeek.SATURDAY,
            "DOM", DayOfWeek.SUNDAY);

    /** Ids válidos de los catálogos, o null si no se verifican. */
    private final Set<String> comerciosConocidos;
    private final Set<String> mediosConocidos;
    private final Set<String> emisoresConocidos;
    private final Set<String> suscripcionesConocidas;

    /**
     * Lector que verifica que cada beneficio apunte a comercios, medios de pago,
     * emisores y suscripciones que existen en los catálogos. Es el equivalente de una foreign key:
     * sin esto, un id mal escrito ("narnaja-x") cargaría una promo que no se
     * aplicaría nunca, sin que nadie se entere.
     */
    public LectorCsvBeneficios(Set<String> comerciosConocidos, Set<String> mediosConocidos,
                               Set<String> emisoresConocidos, Set<String> suscripcionesConocidas) {
        this.comerciosConocidos = Set.copyOf(Objects.requireNonNull(comerciosConocidos, "los comercios no pueden ser null"));
        this.mediosConocidos = Set.copyOf(Objects.requireNonNull(mediosConocidos, "los medios no pueden ser null"));
        this.emisoresConocidos = Set.copyOf(Objects.requireNonNull(emisoresConocidos, "los emisores no pueden ser null"));
        this.suscripcionesConocidas = Set.copyOf(
                Objects.requireNonNull(suscripcionesConocidas, "las suscripciones no pueden ser null"));
    }

    /** Lector que solo verifica el formato, sin mirar los catálogos. */
    public LectorCsvBeneficios() {
        this.comerciosConocidos = null;
        this.mediosConocidos = null;
        this.emisoresConocidos = null;
        this.suscripcionesConocidas = null;
    }

    /** Lee un archivo CSV en UTF-8. */
    public List<Beneficio> leer(Path archivo) throws IOException {
        Objects.requireNonNull(archivo, "el archivo no puede ser null");
        try (Reader reader = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            return leer(reader);
        }
    }

    /**
     * Lee el CSV desde un {@link Reader}. Recibir un Reader y no una ruta permite
     * testear con el CSV escrito como texto, sin archivos temporales.
     *
     * @throws ArchivoCsvInvalidoException si hay al menos un error; no se carga nada
     */
    public List<Beneficio> leer(Reader reader) throws IOException {
        return LectorCsv.leer(reader, ENCABEZADO, COLUMNAS_OPCIONALES, (campos, numeroDeLinea) -> parsear(campos));
    }

    private Beneficio parsear(String[] campos) {
        String tipo = campos[0];
        String comercioId = conocido(obligatorio("comercio_id", campos[1]), comerciosConocidos, "comercio", "comercios");
        String porcentaje = campos[6];
        String tope = campos[7];
        String cuotas = campos[8];

        Condiciones condiciones = new Condiciones(
                comercioId,
                alcance(campos[2], campos[3], campos[4], campos[5]),
                dias(campos[9]),
                fecha("desde", campos[10]),
                fecha("hasta", campos[11]),
                campos[14].isEmpty() ? null : decimal("minimo", campos[14]),
                campos[15].isEmpty() ? null
                        : conocido(campos[15], suscripcionesConocidas, "suscripción", "suscripciones"));
        Relevamiento relevamiento = new Relevamiento(
                campos[12].isEmpty() ? null : campos[12],
                campos[13].isEmpty() ? null : fecha("relevado", campos[13]));

        return switch (tipo) {
            case "DESCUENTO" -> {
                vacio("cuotas", cuotas, tipo);
                yield new BeneficioDescuento(
                        condiciones,
                        decimal("porcentaje", obligatorio("porcentaje", porcentaje)),
                        tope.isEmpty() ? null : decimal("tope", tope),
                        relevamiento);
            }
            case "CUOTAS" -> {
                vacio("porcentaje", porcentaje, tipo);
                vacio("tope", tope, tipo);
                yield new BeneficioCuotas(condiciones, entero("cuotas", obligatorio("cuotas", cuotas)), relevamiento);
            }
            default -> throw new IllegalArgumentException(
                    "tipo \"" + tipo + "\" desconocido, se espera DESCUENTO o CUOTAS");
        };
    }

    /** Las columnas vacías no filtran. Que haya al menos un criterio lo valida {@link Alcance}. */
    private Alcance alcance(String medioId, String emisorId, String red, String tipoMedio) {
        return new Alcance(
                medioId.isEmpty() ? null : conocido(medioId, mediosConocidos, "medio de pago", "medios de pago"),
                emisorId.isEmpty() ? null : conocido(emisorId, emisoresConocidos, "emisor", "emisores"),
                enumerado("red", red, Red.class),
                enumerado("tipo_medio", tipoMedio, TipoMedioDePago.class));
    }

    private static LocalDate fecha(String columna, String valor) {
        obligatorio(columna, valor);
        try {
            return LocalDate.parse(valor, FORMATO_FECHA);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "fecha " + columna + " \"" + valor + "\" inválida, se espera dd/mm/aaaa");
        }
    }

    /** Vacío devuelve un set vacío, que {@link Condiciones} interpreta como todos los días. */
    private static Set<DayOfWeek> dias(String valor) {
        Set<DayOfWeek> dias = EnumSet.noneOf(DayOfWeek.class);
        if (valor.isEmpty()) {
            return dias;
        }
        for (String abreviatura : valor.split("\\|", -1)) {
            DayOfWeek dia = DIAS.get(abreviatura.strip());
            if (dia == null) {
                throw new IllegalArgumentException(
                        "día \"" + abreviatura.strip() + "\" desconocido, se espera LUN, MAR, MIE, JUE, VIE, SAB o DOM");
            }
            dias.add(dia);
        }
        return dias;
    }
}
