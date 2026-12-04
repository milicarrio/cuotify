package com.cuotify.aplicacion;

import java.util.List;

/**
 * La consulta nombra comercios o medios de pago que no existen. Junta todos los
 * problemas para informarlos de una vez, con el mismo criterio que los CSV.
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
