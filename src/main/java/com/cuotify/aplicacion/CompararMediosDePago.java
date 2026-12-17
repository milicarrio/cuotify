package com.cuotify.aplicacion;

import com.cuotify.dominio.CalculadoraDeAhorro;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Comparador;
import com.cuotify.dominio.Compra;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.ResultadoComparacion;
import com.cuotify.dominio.TasaMensual;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Caso de uso: "¿con cuál de mis medios de pago me conviene pagar esta compra?".
 *
 * <p>Traduce ids a objetos del dominio usando los repositorios, completa lo que
 * la consulta no trae (la fecha de hoy, la tasa por defecto) y le delega la
 * decisión al {@link Comparador}. No tiene reglas de negocio propias: esas viven
 * en el dominio.
 *
 * <p>Es Java puro, sin anotaciones de Spring: la configuración de infraestructura
 * se encarga de construirlo.
 */
public final class CompararMediosDePago {

    private final RepositorioDeComercios comercios;
    private final RepositorioDeMediosDePago mediosDePago;
    private final RepositorioDeBeneficios beneficios;
    private final RepositorioDeSuscripciones suscripciones;
    private final TasaMensual tasaPorDefecto;
    private final Clock reloj;

    /**
     * @param reloj de dónde sale "hoy"; inyectarlo permite que los tests fijen la fecha
     */
    public CompararMediosDePago(RepositorioDeComercios comercios,
                                RepositorioDeMediosDePago mediosDePago,
                                RepositorioDeBeneficios beneficios,
                                RepositorioDeSuscripciones suscripciones,
                                TasaMensual tasaPorDefecto,
                                Clock reloj) {
        this.comercios = Objects.requireNonNull(comercios, "el repositorio de comercios no puede ser null");
        this.mediosDePago = Objects.requireNonNull(mediosDePago, "el repositorio de medios no puede ser null");
        this.beneficios = Objects.requireNonNull(beneficios, "el repositorio de beneficios no puede ser null");
        this.suscripciones = Objects.requireNonNull(suscripciones, "el repositorio de suscripciones no puede ser null");
        this.tasaPorDefecto = Objects.requireNonNull(tasaPorDefecto, "la tasa por defecto no puede ser null");
        this.reloj = Objects.requireNonNull(reloj, "el reloj no puede ser null");
    }

    /**
     * @throws ConsultaInvalidaException si el comercio, algún medio de pago o alguna
     *                                   suscripción no existe,
     *                                   o si el dominio rechaza el monto
     */
    public Comparacion ejecutar(ConsultaDeComparacion consulta) {
        Objects.requireNonNull(consulta, "la consulta no puede ser null");

        List<String> errores = new ArrayList<>();

        Optional<Comercio> comercio = comercios.buscarPorId(consulta.comercioId());
        if (comercio.isEmpty()) {
            errores.add("comercio \"" + consulta.comercioId() + "\" desconocido");
        }

        // LinkedHashSet: descarta ids repetidos y conserva el orden en que llegaron.
        List<MedioDePago> medios = new ArrayList<>();
        for (String id : new LinkedHashSet<>(consulta.mediosDePagoIds())) {
            mediosDePago.buscarPorId(id).ifPresentOrElse(
                    medios::add,
                    () -> errores.add("medio de pago \"" + id + "\" desconocido"));
        }

        // Una suscripción desconocida es un error y no se ignora: el resultado sería
        // distinto del que quien consulta cree estar pidiendo.
        Set<String> idsDeSuscripciones = new LinkedHashSet<>();
        for (String id : new LinkedHashSet<>(consulta.suscripcionesIds())) {
            if (suscripciones.buscarPorId(id).isPresent()) {
                idsDeSuscripciones.add(id);
            } else {
                errores.add("suscripción \"" + id + "\" desconocida");
            }
        }

        if (!errores.isEmpty()) {
            throw new ConsultaInvalidaException(errores);
        }

        LocalDate fecha = consulta.fecha() != null ? consulta.fecha() : LocalDate.now(reloj);
        TasaMensual tasa = consulta.tasa() != null ? consulta.tasa() : tasaPorDefecto;
        Compra compra;
        try {
            compra = new Compra(comercio.orElseThrow(), consulta.monto(), fecha);
        } catch (IllegalArgumentException e) {
            // El monto viene de quien consulta: si el dominio lo rechaza, la consulta es inválida.
            throw new ConsultaInvalidaException(List.of(e.getMessage()));
        }

        // El comparador es barato de crear y la tasa puede variar en cada consulta.
        List<ResultadoComparacion> resultados = new Comparador(new CalculadoraDeAhorro(tasa))
                .comparar(compra, medios, beneficios.delComercio(compra.comercio().id()), idsDeSuscripciones);

        return new Comparacion(compra, tasa, resultados);
    }
}
