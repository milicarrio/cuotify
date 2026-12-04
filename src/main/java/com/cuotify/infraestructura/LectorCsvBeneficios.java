package com.cuotify.infraestructura;

import com.cuotify.dominio.Beneficio;
import com.cuotify.dominio.BeneficioCuotas;
import com.cuotify.dominio.BeneficioDescuento;
import com.cuotify.dominio.Condiciones;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Lee beneficios desde un CSV con este formato:
 *
 * <pre>
 * tipo,comercio_id,medio_de_pago_id,porcentaje,tope,cuotas,dias,desde,hasta
 * DESCUENTO,carrefour,naranja-x,30,6000,,MIE|VIE,01/12/2026,31/12/2026
 * CUOTAS,carrefour,naranja-x,,,6,,01/12/2026,31/12/2026
 * </pre>
 *
 * <ul>
 *   <li>{@code tipo} es el discriminador: DESCUENTO o CUOTAS. Las columnas que no
 *       corresponden al tipo tienen que quedar vacías.</li>
 *   <li>{@code dias}: LUN, MAR, MIE, JUE, VIE, SAB, DOM separados por {@code |};
 *       vacío significa todos los días.</li>
 *   <li>Fechas en dd/mm/aaaa, con dos dígitos para día y mes.</li>
 *   <li>Decimales con punto. Ningún campo puede llevar comas: no hay soporte para
 *       comillas, porque el formato lo definimos nosotros.</li>
 *   <li>Las líneas en blanco y las que empiezan con {@code #} se ignoran.</li>
 * </ul>
 *
 * <p>Todo o nada: si alguna línea tiene errores no se carga ninguna, y se informan
 * todos los errores juntos. Las reglas de negocio (porcentaje entre 0 y 100,
 * vigencia no invertida, etc.) no se repiten acá: las validan los constructores
 * del dominio, y este lector solo les agrega el número de línea.
 */
public final class LectorCsvBeneficios {

    static final String ENCABEZADO = "tipo,comercio_id,medio_de_pago_id,porcentaje,tope,cuotas,dias,desde,hasta";
    private static final int COLUMNAS = 9;

    /** Marca de orden de bytes que Excel pone al principio de los archivos UTF-8. */
    private static final char BOM = '﻿';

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
     * @throws ArchivoDeBeneficiosInvalidoException si hay al menos un error; no se carga nada
     */
    public List<Beneficio> leer(Reader reader) throws IOException {
        Objects.requireNonNull(reader, "el reader no puede ser null");

        BufferedReader lineas = new BufferedReader(reader);
        List<Beneficio> beneficios = new ArrayList<>();
        List<String> errores = new ArrayList<>();
        boolean encabezadoLeido = false;
        int numeroDeLinea = 0;

        String linea;
        while ((linea = lineas.readLine()) != null) {
            numeroDeLinea++;
            if (numeroDeLinea == 1 && !linea.isEmpty() && linea.charAt(0) == BOM) {
                linea = linea.substring(1);
            }
            if (linea.isBlank() || linea.strip().startsWith("#")) {
                continue;
            }

            if (!encabezadoLeido) {
                if (!linea.strip().equals(ENCABEZADO)) {
                    // Sin el encabezado esperado no sabemos qué es cada columna: no tiene sentido seguir.
                    throw new ArchivoDeBeneficiosInvalidoException(List.of(
                            "línea " + numeroDeLinea + ": encabezado inesperado, se espera \"" + ENCABEZADO + "\""));
                }
                encabezadoLeido = true;
                continue;
            }

            try {
                beneficios.add(parsearLinea(linea));
            } catch (IllegalArgumentException e) {
                errores.add("línea " + numeroDeLinea + ": " + e.getMessage());
            }
        }

        if (!encabezadoLeido) {
            throw new ArchivoDeBeneficiosInvalidoException(List.of("el archivo está vacío, falta el encabezado"));
        }
        if (!errores.isEmpty()) {
            throw new ArchivoDeBeneficiosInvalidoException(errores);
        }
        return List.copyOf(beneficios);
    }

    private static Beneficio parsearLinea(String linea) {
        // El -1 conserva las columnas vacías del final; sin él, "...,,," perdería columnas.
        String[] campos = linea.split(",", -1);
        if (campos.length != COLUMNAS) {
            throw new IllegalArgumentException(
                    "se esperan " + COLUMNAS + " columnas y hay " + campos.length
                            + " (¿un decimal con coma en vez de punto?)");
        }
        for (int i = 0; i < campos.length; i++) {
            campos[i] = campos[i].strip();
        }

        String tipo = campos[0];
        String porcentaje = campos[3];
        String tope = campos[4];
        String cuotas = campos[5];

        Condiciones condiciones = new Condiciones(
                obligatorio("comercio_id", campos[1]),
                obligatorio("medio_de_pago_id", campos[2]),
                dias(campos[6]),
                fecha("desde", campos[7]),
                fecha("hasta", campos[8]));

        return switch (tipo) {
            case "DESCUENTO" -> {
                vacio("cuotas", cuotas, tipo);
                yield new BeneficioDescuento(
                        condiciones,
                        decimal("porcentaje", obligatorio("porcentaje", porcentaje)),
                        tope.isEmpty() ? null : decimal("tope", tope));
            }
            case "CUOTAS" -> {
                vacio("porcentaje", porcentaje, tipo);
                vacio("tope", tope, tipo);
                yield new BeneficioCuotas(condiciones, entero("cuotas", obligatorio("cuotas", cuotas)));
            }
            default -> throw new IllegalArgumentException(
                    "tipo \"" + tipo + "\" desconocido, se espera DESCUENTO o CUOTAS");
        };
    }

    private static String obligatorio(String columna, String valor) {
        if (valor.isEmpty()) {
            throw new IllegalArgumentException("falta " + columna);
        }
        return valor;
    }

    private static void vacio(String columna, String valor, String tipo) {
        if (!valor.isEmpty()) {
            throw new IllegalArgumentException(columna + " tiene que quedar vacía en un beneficio " + tipo);
        }
    }

    private static BigDecimal decimal(String columna, String valor) {
        try {
            return new BigDecimal(valor);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(columna + " \"" + valor + "\" no es un número");
        }
    }

    private static int entero(String columna, String valor) {
        try {
            return Integer.parseInt(valor);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(columna + " \"" + valor + "\" no es un número entero");
        }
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
