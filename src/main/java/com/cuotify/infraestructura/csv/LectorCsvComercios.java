package com.cuotify.infraestructura.csv;

import static com.cuotify.infraestructura.csv.LectorCsv.obligatorio;

import com.cuotify.dominio.Comercio;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Lee el catálogo de comercios desde un CSV:
 *
 * <pre>
 * id,nombre,rubro
 * carrefour,Carrefour,Supermercado
 * </pre>
 *
 * <p>Los ids no se pueden repetir. Las reglas comunes a todos los CSV están en {@link LectorCsv}.
 */
public final class LectorCsvComercios {

    static final String ENCABEZADO = "id,nombre,rubro";

    /** Lee un archivo CSV en UTF-8. */
    public List<Comercio> leer(Path archivo) throws IOException {
        Objects.requireNonNull(archivo, "el archivo no puede ser null");
        try (Reader reader = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            return leer(reader);
        }
    }

    /** @throws ArchivoCsvInvalidoException si hay al menos un error; no se carga nada */
    public List<Comercio> leer(Reader reader) throws IOException {
        Map<String, Integer> lineaDeCadaId = new HashMap<>();
        return LectorCsv.leer(reader, ENCABEZADO, (campos, numeroDeLinea) -> {
            String id = obligatorio("id", campos[0]);
            Integer lineaAnterior = lineaDeCadaId.putIfAbsent(id, numeroDeLinea);
            if (lineaAnterior != null) {
                throw new IllegalArgumentException("id \"" + id + "\" repetido, ya está en la línea " + lineaAnterior);
            }
            return new Comercio(id, obligatorio("nombre", campos[1]), obligatorio("rubro", campos[2]));
        });
    }
}
