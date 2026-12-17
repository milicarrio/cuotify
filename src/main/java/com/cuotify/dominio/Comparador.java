package com.cuotify.dominio;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Responde la pregunta central de Cuotify: de los medios de pago que tengo,
 * con cuál me conviene pagar esta compra.
 *
 * <p>Para cada medio de pago se queda con el beneficio aplicable que más ahorra
 * en pesos de hoy (no se acumulan) y devuelve los resultados del más conveniente
 * al menos conveniente.
 *
 * <p>No guarda estado: los beneficios entran en cada llamada. Así, quien lo use
 * puede traer de la base solo los beneficios del comercio de la compra.
 */
public final class Comparador {

    /** Mayor ahorro primero; ante empate, por nombre para que el orden sea estable. */
    private static final Comparator<ResultadoComparacion> MAS_CONVENIENTE_PRIMERO =
            Comparator.comparing(ResultadoComparacion::ahorro, Comparator.reverseOrder())
                    .thenComparing(resultado -> resultado.medioDePago().nombre());

    /** Para elegir entre beneficios de un mismo medio: más ahorro; ante empate, más seguro. */
    private static final Comparator<ResultadoComparacion> MEJOR_BENEFICIO =
            Comparator.comparing(ResultadoComparacion::ahorro)
                    .thenComparingInt(resultado -> certeza(resultado.beneficio()));

    private final CalculadoraDeAhorro calculadora;

    public Comparador(CalculadoraDeAhorro calculadora) {
        this.calculadora = Objects.requireNonNull(calculadora, "la calculadora no puede ser null");
    }

    /**
     * Compara todos los medios de pago para una compra.
     *
     * @param compra            la compra a pagar
     * @param mediosDisponibles medios de pago que tiene el usuario
     * @param beneficios        beneficios conocidos; puede incluir otros comercios,
     *                          medios o fechas, se filtran acá
     * @param suscripciones     ids de las suscripciones que tiene el usuario; vacío si ninguna
     * @return un resultado por cada medio de pago, incluso los que no tienen
     *         beneficio, del más conveniente al menos conveniente
     */
    public List<ResultadoComparacion> comparar(Compra compra,
                                               List<MedioDePago> mediosDisponibles,
                                               List<Beneficio> beneficios,
                                               Set<String> suscripciones) {
        Objects.requireNonNull(compra, "la compra no puede ser null");
        Objects.requireNonNull(mediosDisponibles, "los medios disponibles no pueden ser null");
        Objects.requireNonNull(beneficios, "los beneficios no pueden ser null");
        Objects.requireNonNull(suscripciones, "las suscripciones no pueden ser null: si no hay, va vacío");

        return mediosDisponibles.stream()
                .map(medio -> evaluar(compra, medio, beneficios, suscripciones))
                .sorted(MAS_CONVENIENTE_PRIMERO)
                .toList();
    }

    /** Como {@link #comparar(Compra, List, List, Set)}, para un usuario sin suscripciones. */
    public List<ResultadoComparacion> comparar(Compra compra,
                                               List<MedioDePago> mediosDisponibles,
                                               List<Beneficio> beneficios) {
        return comparar(compra, mediosDisponibles, beneficios, Set.of());
    }

    /** El medio de pago más conveniente, o vacío si no hay medios disponibles. */
    public Optional<ResultadoComparacion> mejorOpcion(Compra compra,
                                                      List<MedioDePago> mediosDisponibles,
                                                      List<Beneficio> beneficios) {
        return comparar(compra, mediosDisponibles, beneficios).stream().findFirst();
    }

    /** Evalúa un medio de pago puntual, quedándose con su mejor beneficio aplicable. */
    private ResultadoComparacion evaluar(Compra compra, MedioDePago medio, List<Beneficio> beneficios,
                                         Set<String> suscripciones) {
        return beneficios.stream()
                .filter(beneficio -> beneficio.aplicaA(compra, medio, suscripciones))
                .map(beneficio -> new ResultadoComparacion(
                        medio,
                        compra.monto(),
                        beneficio,
                        calculadora.ahorroEnPesosDeHoy(beneficio, compra.monto())))
                .max(MEJOR_BENEFICIO)
                .orElseGet(() -> ResultadoComparacion.sinBeneficio(medio, compra.monto()));
    }

    /**
     * Cuán seguro es el ahorro de un beneficio; mayor es más seguro. El de un
     * descuento es plata de hoy; el de las cuotas depende de la tasa supuesta.
     * Switch exhaustivo: un tipo nuevo de beneficio obliga a decidir su lugar acá.
     */
    private static int certeza(Beneficio beneficio) {
        return switch (beneficio) {
            case BeneficioDescuento descuento -> 1;
            case BeneficioCuotas cuotas -> 0;
        };
    }
}
