package com.cuotify.infraestructura.web;

import com.cuotify.aplicacion.ConsultaInvalidaException;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Convierte los errores en respuestas {@code ProblemDetail} (RFC 9457), el
 * formato estándar de errores HTTP en JSON:
 *
 * <pre>
 * { "status": 400, "title": "Consulta inválida", "detail": "...", "errores": [...] }
 * </pre>
 *
 * <p>Todos son 400: el problema está en lo que mandó quien consulta. Heredar de
 * {@link ResponseEntityExceptionHandler} hace que los errores propios de Spring
 * (falta un parámetro, un número mal escrito) salgan con el mismo formato.
 */
@RestControllerAdvice(assignableTypes = ComparacionController.class)
public class ManejadorDeErrores extends ResponseEntityExceptionHandler {

    private static final String TITULO = "Consulta inválida";

    /**
     * Datos inválidos en la consulta: ids desconocidos o valores que el dominio
     * rechaza. Se listan todos.
     *
     * <p>A propósito no hay un manejador para IllegalArgumentException en general:
     * Spring y el propio código también la usan para errores de programación, y
     * esos tienen que dar 500, no hacerle creer al usuario que mandó algo mal.
     */
    @ExceptionHandler(ConsultaInvalidaException.class)
    ProblemDetail consultaInvalida(ConsultaInvalidaException e) {
        ProblemDetail problema = problema(String.join("; ", e.errores()));
        problema.setProperty("errores", e.errores());
        return problema;
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(e, problema("falta el parámetro " + e.getParameterName()), headers, status, request);
    }

    /** Un parámetro que no se puede convertir: "monto=mil", "fecha=09/12/2026". */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String nombre = e instanceof MethodArgumentTypeMismatchException deMetodo ? deMetodo.getName() : e.getPropertyName();
        String detalle = "el parámetro " + nombre + " tiene un valor inválido: \"" + e.getValue() + "\""
                + pista(e.getRequiredType());
        return handleExceptionInternal(e, problema(detalle), headers, status, request);
    }

    private static String pista(Class<?> tipo) {
        if (tipo == LocalDate.class) {
            return " (se espera aaaa-mm-dd)";
        }
        if (tipo == BigDecimal.class) {
            return " (se espera un número, con punto decimal)";
        }
        return "";
    }

    private static ProblemDetail problema(String detalle) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detalle);
        problema.setTitle(TITULO);
        return problema;
    }
}
