package com.cuotify.infraestructura.jpa;

import com.cuotify.dominio.Alcance;
import com.cuotify.dominio.Beneficio;
import com.cuotify.dominio.Condiciones;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.Relevamiento;
import com.cuotify.dominio.TipoMedioDePago;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/**
 * La fila de la tabla {@code beneficio}, con sus días.
 *
 * <p>Herencia {@code SINGLE_TABLE}: los dos tipos de beneficio viven en una sola
 * tabla y la columna {@code tipo} dice cuál es cada fila. Hibernate lee esa
 * columna y crea un {@link DescuentoEntidad} o un {@link CuotasEntidad}. Es la
 * estrategia más simple y la más rápida para leer: no necesita JOIN entre tablas.
 *
 * <p>Cada subclase sabe convertirse a su record del dominio: acá se usa
 * polimorfismo y no un switch, porque las entidades sí son una jerarquía de
 * clases (JPA lo exige) y no hay ninguna otra operación sobre ellas.
 */
@Entity
@Table(name = "beneficio")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "tipo")
abstract class BeneficioEntidad {

    @Id
    private Long id;

    private String comercioId;

    // El alcance: a qué medios aplica. Las columnas en NULL no filtran.
    private String medioDePagoId;
    private String emisorId;
    @Enumerated(EnumType.STRING)
    private Red red;
    @Enumerated(EnumType.STRING)
    private TipoMedioDePago tipoMedio;

    private LocalDate vigenciaDesde;
    private LocalDate vigenciaHasta;

    /** Null si el beneficio no pide una compra mínima. */
    private BigDecimal montoMinimo;

    /** Null si el beneficio no pide ninguna suscripción. */
    private String suscripcionId;

    /** Sin filas en {@code beneficio_dia}: vale todos los días, igual que en el dominio. */
    @ElementCollection
    @CollectionTable(name = "beneficio_dia", joinColumns = @JoinColumn(name = "beneficio_id"))
    @Column(name = "dia")
    @Enumerated(EnumType.STRING)
    private Set<DayOfWeek> dias = new HashSet<>();

    // De dónde salió el dato y cuándo se chequeó. NULL si no se sabe.
    private String fuente;
    private LocalDate relevadoEl;

    /** Para JPA. */
    protected BeneficioEntidad() {
    }

    abstract Beneficio aDominio();

    protected Relevamiento relevamiento() {
        return new Relevamiento(fuente, relevadoEl);
    }

    protected Condiciones condiciones() {
        Set<DayOfWeek> copia = dias.isEmpty() ? EnumSet.noneOf(DayOfWeek.class) : EnumSet.copyOf(dias);
        return new Condiciones(comercioId, new Alcance(medioDePagoId, emisorId, red, tipoMedio),
                copia, vigenciaDesde, vigenciaHasta, montoMinimo, suscripcionId);
    }
}
