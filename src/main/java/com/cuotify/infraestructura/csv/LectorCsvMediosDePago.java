package com.cuotify.infraestructura.csv;

import static com.cuotify.infraestructura.csv.LectorCsv.obligatorio;

import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.TipoMedioDePago;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Lee el catálogo de medios de pago desde un CSV:
 *
 * <pre>
 * id,nombre,tipo
 * naranja-x,Naranja X,TARJETA_CREDITO
 * </pre>
 *
 * <p>{@code tipo} es TARJETA_CREDITO, TARJETA_DEBITO o BILLETERA_VIRTUAL. Los ids
 * no se pueden repetir. Las reglas comunes a todos los CSV están en {@link LectorCsv}.
 */
public final class LectorCsvMediosDePago {

    static final String ENCABEZADO = "id,nombre,tipo";

    private static final String TIPOS_VALIDOS = Arrays.stream(TipoMedioDePago.values())
            .map(Enum::name)
            .collect(Collectors.joining(", "));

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
            return new MedioDePago(id, obligatorio("nombre", campos[1]), tipo(obligatorio("tipo", campos[2])));
        });
    }

    private static TipoMedioDePago tipo(String valor) {
        try {
            return TipoMedioDePago.valueOf(valor);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("tipo \"" + valor + "\" desconocido, se espera " + TIPOS_VALIDOS);
        }
    }
}
