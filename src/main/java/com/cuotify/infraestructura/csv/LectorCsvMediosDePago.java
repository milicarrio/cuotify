package com.cuotify.infraestructura.csv;

import static com.cuotify.infraestructura.csv.LectorCsv.conocido;
import static com.cuotify.infraestructura.csv.LectorCsv.enumerado;
import static com.cuotify.infraestructura.csv.LectorCsv.obligatorio;

import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.TipoMedioDePago;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Lee el catálogo de medios de pago desde un CSV:
 *
 * <pre>
 * id,nombre,tipo,emisor_id,red
 * naranja-x,Naranja X,TARJETA_CREDITO,naranja-x,VISA
 * mercado-pago,Mercado Pago,BILLETERA_VIRTUAL,mercado-pago,
 * </pre>
 *
 * <p>{@code tipo} es TARJETA_CREDITO, TARJETA_DEBITO o BILLETERA_VIRTUAL. {@code red}
 * es VISA, MASTERCARD, AMERICAN_EXPRESS o CABAL, y queda vacía en una billetera.
 * Los ids no se pueden repetir. Las reglas comunes a todos los CSV están en {@link LectorCsv}.
 */
public final class LectorCsvMediosDePago {

    static final String ENCABEZADO = "id,nombre,tipo,emisor_id,red";

    /** Ids válidos de emisores, o null si no se verifican. */
    private final Set<String> emisoresConocidos;

    /** Lector que verifica que cada medio apunte a un emisor del catálogo, como una foreign key. */
    public LectorCsvMediosDePago(Set<String> emisoresConocidos) {
        this.emisoresConocidos = Set.copyOf(Objects.requireNonNull(emisoresConocidos, "los emisores no pueden ser null"));
    }

    /** Lector que solo verifica el formato, sin mirar el catálogo de emisores. */
    public LectorCsvMediosDePago() {
        this.emisoresConocidos = null;
    }

    /** Lee un archivo CSV en UTF-8. */
    public List<MedioDePago> leer(Path archivo) throws IOException {
        Objects.requireNonNull(archivo, "el archivo no puede ser null");
        try (Reader reader = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            return leer(reader);
        }
    }

    /** @throws ArchivoCsvInvalidoException si hay al menos un error; no se carga nada */
    public List<MedioDePago> leer(Reader reader) throws IOException {
        Map<String, Integer> lineaDeCadaId = new HashMap<>();
        return LectorCsv.leer(reader, ENCABEZADO, (campos, numeroDeLinea) -> {
            String id = obligatorio("id", campos[0]);
            Integer lineaAnterior = lineaDeCadaId.putIfAbsent(id, numeroDeLinea);
            if (lineaAnterior != null) {
                throw new IllegalArgumentException("id \"" + id + "\" repetido, ya está en la línea " + lineaAnterior);
            }
            return new MedioDePago(
                    id,
                    obligatorio("nombre", campos[1]),
                    enumerado("tipo", obligatorio("tipo", campos[2]), TipoMedioDePago.class),
                    conocido(obligatorio("emisor_id", campos[3]), emisoresConocidos, "emisor", "emisores"),
                    enumerado("red", campos[4], Red.class));
        });
    }
}
