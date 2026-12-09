package com.cuotify.infraestructura.csv;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lo común a todos los CSV de Cuotify: encabezado obligatorio, BOM de Excel,
 * comentarios con {@code #}, líneas en blanco, cantidad de columnas y la regla de
 * todo o nada. Cada lector concreto solo dice cómo convertir los campos de una
 * línea en un objeto.
 *
 * <p>Formato: campos separados por coma, sin comillas (ningún campo de nuestros
 * archivos lleva comas: un texto libre como la fuente de un beneficio tampoco
 * puede tenerlas), espacios alrededor de los campos ignorados.
 */
final class LectorCsv {

    /** Marca de orden de bytes que Excel pone al principio de los archivos UTF-8. */
    private static final char BOM = '﻿';

    /** Convierte los campos de una línea en un objeto, o lanza IllegalArgumentException. */
    @FunctionalInterface
    interface ParserDeLinea<T> {
        T parsear(String[] campos, int numeroDeLinea);
    }

    private LectorCsv() {
    }

    /**
     * @throws ArchivoCsvInvalidoException si hay al menos un error; no se carga nada
     */
    static <T> List<T> leer(Reader reader, String encabezado, ParserDeLinea<T> parser) throws IOException {
        return leer(reader, encabezado, "", parser);
    }

    /**
     * Como {@link #leer(Reader, String, ParserDeLinea)}, con columnas opcionales al
     * final, en orden: el archivo puede traer ninguna, las primeras, o todas. Así un
     * archivo de antes de que se agregara una columna sigue cargando. Las que el
     * archivo no trae, el parser las recibe vacías: siempre ve la misma cantidad de
     * campos.
     *
     * <p>Lo que no se acepta es saltear una: con "fuente,relevado,minimo", un
     * encabezado que termina en "fuente,minimo" es un error, porque correría los
     * datos de columna.
     *
     * @param columnasOpcionales separadas por coma, por ejemplo {@code "fuente,relevado"}
     */
    static <T> List<T> leer(Reader reader, String encabezado, String columnasOpcionales,
                            ParserDeLinea<T> parser) throws IOException {
        Objects.requireNonNull(reader, "el reader no puede ser null");

        String encabezadoCompleto = columnasOpcionales.isEmpty() ? encabezado : encabezado + "," + columnasOpcionales;
        int columnasEnTotal = encabezadoCompleto.split(",", -1).length;
        int columnas = columnasEnTotal;
        BufferedReader lineas = new BufferedReader(reader);
        List<T> objetos = new ArrayList<>();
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
                String leido = linea.strip();
                if (esEncabezadoAceptado(leido, encabezado, encabezadoCompleto)) {
                    columnas = leido.split(",", -1).length;
                } else {
                    // Sin el encabezado esperado no sabemos qué es cada columna: no tiene sentido seguir.
                    String esperado = columnasOpcionales.isEmpty() ? "\"" + encabezado + "\""
                            : "\"" + encabezadoCompleto + "\" (las últimas columnas, " + columnasOpcionales
                                    + ", son opcionales)";
                    throw new ArchivoCsvInvalidoException(List.of(
                            "línea " + numeroDeLinea + ": encabezado inesperado, se espera " + esperado));
                }
                encabezadoLeido = true;
                continue;
            }

            try {
                objetos.add(parser.parsear(campos(linea, columnas, columnasEnTotal), numeroDeLinea));
            } catch (IllegalArgumentException e) {
                errores.add("línea " + numeroDeLinea + ": " + e.getMessage());
            }
        }

        if (!encabezadoLeido) {
            throw new ArchivoCsvInvalidoException(List.of("el archivo está vacío, falta el encabezado"));
        }
        if (!errores.isEmpty()) {
            throw new ArchivoCsvInvalidoException(errores);
        }
        return List.copyOf(objetos);
    }

    /**
     * El encabezado obligatorio seguido de cero, algunas o todas las opcionales, en
     * orden: o sea, el completo cortado justo antes de una coma, sin perder ninguna
     * columna obligatoria.
     */
    private static boolean esEncabezadoAceptado(String leido, String encabezado, String encabezadoCompleto) {
        boolean tieneLasObligatorias = leido.equals(encabezado) || leido.startsWith(encabezado + ",");
        boolean esElCompletoOUnaParte = leido.equals(encabezadoCompleto) || encabezadoCompleto.startsWith(leido + ",");
        return tieneLasObligatorias && esElCompletoOUnaParte;
    }

    /**
     * @param columnas        las que tiene que tener la línea, según el encabezado del archivo
     * @param columnasEnTotal las que recibe el parser: si el archivo no trae las
     *                        opcionales, van vacías
     */
    private static String[] campos(String linea, int columnas, int columnasEnTotal) {
        // El -1 conserva las columnas vacías del final; sin él, "...,,," perdería columnas.
        String[] leidos = linea.split(",", -1);
        if (leidos.length != columnas) {
            throw new IllegalArgumentException(
                    "se esperan " + columnas + " columnas y hay " + leidos.length
                            + " (¿una coma de más, o un decimal con coma en vez de punto?)");
        }
        String[] campos = new String[columnasEnTotal];
        Arrays.fill(campos, "");
        for (int i = 0; i < leidos.length; i++) {
            campos[i] = leidos[i].strip();
        }
        return campos;
    }

    static String obligatorio(String columna, String valor) {
        if (valor.isEmpty()) {
            throw new IllegalArgumentException("falta " + columna);
        }
        return valor;
    }

    static void vacio(String columna, String valor, String tipo) {
        if (!valor.isEmpty()) {
            throw new IllegalArgumentException(columna + " tiene que quedar vacía en un beneficio " + tipo);
        }
    }

    static BigDecimal decimal(String columna, String valor) {
        try {
            return new BigDecimal(valor);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(columna + " \"" + valor + "\" no es un número");
        }
    }

    static int entero(String columna, String valor) {
        try {
            return Integer.parseInt(valor);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(columna + " \"" + valor + "\" no es un número entero");
        }
    }

    /** Un valor de un enum, o null si el campo está vacío. El error lista los valores válidos. */
    static <E extends Enum<E>> E enumerado(String columna, String valor, Class<E> tipo) {
        if (valor.isEmpty()) {
            return null;
        }
        try {
            return Enum.valueOf(tipo, valor);
        } catch (IllegalArgumentException e) {
            String validos = Arrays.stream(tipo.getEnumConstants()).map(Enum::name).collect(Collectors.joining(", "));
            throw new IllegalArgumentException(columna + " \"" + valor + "\" desconocido, se espera " + validos);
        }
    }

    /** Un id que tiene que estar en un catálogo, si el lector lo verifica (catalogo no null). */
    static String conocido(String id, Set<String> catalogo, String queEs, String nombreDelCatalogo) {
        if (catalogo != null && !catalogo.contains(id)) {
            throw new IllegalArgumentException(
                    queEs + " \"" + id + "\" no está en el catálogo de " + nombreDelCatalogo);
        }
        return id;
    }
}
