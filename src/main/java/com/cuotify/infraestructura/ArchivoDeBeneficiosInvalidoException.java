package com.cuotify.infraestructura;

import java.util.List;

/**
 * El archivo de beneficios tiene errores y no se cargó nada.
 *
 * <p>Junta todos los errores encontrados, cada uno con su número de línea, para
 * que quien edita el archivo pueda corregirlos de una vez y no de a uno.
 */
public class ArchivoDeBeneficiosInvalidoException extends RuntimeException {

    private final List<String> errores;

    public ArchivoDeBeneficiosInvalidoException(List<String> errores) {
        super("el archivo de beneficios tiene " + errores.size() + " error(es):\n" + String.join("\n", errores));
        this.errores = List.copyOf(errores);
    }

    /** Cada error, con el formato {@code "línea N: descripción"}. */
    public List<String> errores() {
        return errores;
    }
}
