package com.cuotify.aplicacion;

import java.util.List;

/**
 * La consulta tiene datos inválidos: comercios o medios de pago que no existen, o
 * valores que el dominio rechaza. Junta todos los problemas para informarlos de
 * una vez, con el mismo criterio que los CSV.
 *
 * <p>Es la única excepción que significa "el error es de quien consulta". Una
 * IllegalArgumentException suelta, en cambio, indica un error de programación.
 */
public class ConsultaInvalidaException extends RuntimeException {

    private final List<String> errores;

    public ConsultaInvalidaException(List<String> errores) {
        super(String.join("; ", errores));
        this.errores = List.copyOf(errores);
    }

    public List<String> errores() {
        return errores;
    }
}
