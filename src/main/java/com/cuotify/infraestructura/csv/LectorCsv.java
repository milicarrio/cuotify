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
 * archivos lleva comas), espacios alrededor de los campos ignorados.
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
        Objects.requireNonNull(reader, "el reader no puede ser null");

        int columnas = encabezado.split(",", -1).length;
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
                if (!linea.strip().equals(encabezado)) {
                    // Sin el encabezado esperado no sabemos qué es cada columna: no tiene sentido seguir.
                    throw new ArchivoCsvInvalidoException(List.of(
                            "línea " + numeroDeLinea + ": encabezado inesperado, se espera \"" + encabezado + "\""));
                }
                encabezadoLeido = true;
                continue;
            }

            try {
                objetos.add(parser.parsear(campos(linea, columnas), numeroDeLinea));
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

    private static String[] campos(String linea, int columnas) {
        // El -1 conserva las columnas vacías del final; sin él, "...,,," perdería columnas.
        String[] campos = linea.split(",", -1);
        if (campos.length != columnas) {
            throw new IllegalArgumentException(
                    "se esperan " + columnas + " columnas y hay " + campos.length
                            + " (¿una coma de más, o un decimal con coma en vez de punto?)");
        }
        for (int i = 0; i < campos.length; i++) {
            campos[i] = campos[i].strip();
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
