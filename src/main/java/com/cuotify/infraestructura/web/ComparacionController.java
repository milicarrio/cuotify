package com.cuotify.infraestructura.web;

import com.cuotify.aplicacion.CompararMediosDePago;
import com.cuotify.aplicacion.ConsultaDeComparacion;
import com.cuotify.aplicacion.ConsultaInvalidaException;
import com.cuotify.dominio.TasaMensual;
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
 * <p>Opcionales: {@code fecha} (aaaa-mm-dd, por defecto hoy) y {@code tasa}
 * (porcentaje mensual, por defecto el configurado).
 *
 * <p>Es GET porque consultar no cambia nada en el servidor: la misma URL da la
 * misma respuesta, se puede guardar como link y se puede cachear.
 *
 * <p>El controlador solo traduce HTTP a la consulta del caso de uso y el
 * resultado a JSON. No decide nada.
 */
@RestController
public class ComparacionController {

    private final CompararMediosDePago compararMediosDePago;

    public ComparacionController(CompararMediosDePago compararMediosDePago) {
        this.compararMediosDePago = compararMediosDePago;
    }

    @GetMapping("/api/comparaciones")
    public RespuestaComparacion comparar(
            @RequestParam String comercio,
            @RequestParam BigDecimal monto,
            @RequestParam List<String> medios,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) BigDecimal tasa) {

        return RespuestaComparacion.de(compararMediosDePago.ejecutar(
                consulta(comercio, monto, medios, fecha, tasa)));
    }

    /**
     * Arma la consulta con lo que mandó el usuario. Si un constructor la rechaza
     * (tasa negativa, lista de medios vacía), el error es del usuario: se informa
     * como consulta inválida. Se traduce solo acá, y no cualquier
     * IllegalArgumentException, para no disfrazar de 400 un error de programación.
     */
    private static ConsultaDeComparacion consulta(String comercio, BigDecimal monto, List<String> medios,
                                                  LocalDate fecha, BigDecimal tasa) {
        try {
            return new ConsultaDeComparacion(comercio, monto, medios, fecha,
                    tasa == null ? null : TasaMensual.dePorcentaje(tasa.toPlainString()));
        } catch (IllegalArgumentException e) {
            throw new ConsultaInvalidaException(List.of(e.getMessage()));
        }
    }
}
