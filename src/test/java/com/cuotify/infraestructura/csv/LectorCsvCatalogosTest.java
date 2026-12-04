package com.cuotify.infraestructura.csv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.TipoMedioDePago;
import java.io.IOException;
import java.io.StringReader;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Lectores de los catálogos. Las reglas comunes (BOM, comentarios, encabezado,
 * todo o nada) ya las cubre {@link LectorCsvBeneficiosTest}, porque los tres
 * lectores usan el mismo {@link LectorCsv}; acá va solo lo propio de cada uno.
 */
class LectorCsvCatalogosTest {

    private static String csv(String... lineas) {
        return String.join("\n", lineas);
    }

    private static Path recurso(String nombre) throws URISyntaxException {
        return Path.of(LectorCsvCatalogosTest.class.getResource(nombre).toURI());
    }

    @Nested
    @DisplayName("comercios")
    class Comercios {

        private final LectorCsvComercios lector = new LectorCsvComercios();

        @Test
        @DisplayName("lee id, nombre y rubro")
        void leeComercios() throws IOException {
            List<Comercio> comercios = lector.leer(new StringReader(csv(
                    LectorCsvComercios.ENCABEZADO,
                    "carrefour,Carrefour,Supermercado")));

            assertEquals(List.of(new Comercio("carrefour", "Carrefour", "Supermercado")), comercios);
        }

        @Test
        @DisplayName("rechaza ids repetidos e indica dónde estaba el primero")
        void idRepetido() {
            var excepcion = assertThrows(ArchivoCsvInvalidoException.class, () -> lector.leer(new StringReader(csv(
                    LectorCsvComercios.ENCABEZADO,
                    "carrefour,Carrefour,Supermercado",
                    "cordiez,Cordiez,Supermercado",
                    "carrefour,Carrefour Express,Supermercado"))));

            assertEquals(List.of("línea 4: id \"carrefour\" repetido, ya está en la línea 2"), excepcion.errores());
        }

        @Test
        @DisplayName("informa campos obligatorios que faltan")
        void camposObligatorios() {
            var excepcion = assertThrows(ArchivoCsvInvalidoException.class, () -> lector.leer(new StringReader(csv(
                    LectorCsvComercios.ENCABEZADO,
                    ",Carrefour,Supermercado",
                    "cordiez,,Supermercado"))));

            assertEquals(List.of("línea 2: falta id", "línea 3: falta nombre"), excepcion.errores());
        }

        @Test
        @DisplayName("el archivo de ejemplo del proyecto se lee sin errores")
        void archivoDeEjemplo() throws IOException, URISyntaxException {
            assertEquals(2, lector.leer(recurso("/comercios-ejemplo.csv")).size());
        }
    }

    @Nested
    @DisplayName("medios de pago")
    class MediosDePago {

        private final LectorCsvMediosDePago lector = new LectorCsvMediosDePago();

        @Test
        @DisplayName("lee id, nombre y tipo")
        void leeMedios() throws IOException {
            List<MedioDePago> medios = lector.leer(new StringReader(csv(
                    LectorCsvMediosDePago.ENCABEZADO,
                    "naranja-x,Naranja X,TARJETA_CREDITO",
                    "mercado-pago,Mercado Pago,BILLETERA_VIRTUAL")));

            assertEquals(List.of(
                    new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO),
                    new MedioDePago("mercado-pago", "Mercado Pago", TipoMedioDePago.BILLETERA_VIRTUAL)), medios);
        }

        @Test
        @DisplayName("rechaza un tipo desconocido y lista los válidos")
        void tipoDesconocido() {
            var excepcion = assertThrows(ArchivoCsvInvalidoException.class, () -> lector.leer(new StringReader(csv(
                    LectorCsvMediosDePago.ENCABEZADO,
                    "naranja-x,Naranja X,CREDITO"))));

            assertEquals(List.of("línea 2: tipo \"CREDITO\" desconocido, "
                    + "se espera TARJETA_CREDITO, TARJETA_DEBITO, BILLETERA_VIRTUAL"), excepcion.errores());
        }

        @Test
        @DisplayName("rechaza ids repetidos")
        void idRepetido() {
            var excepcion = assertThrows(ArchivoCsvInvalidoException.class, () -> lector.leer(new StringReader(csv(
                    LectorCsvMediosDePago.ENCABEZADO,
                    "naranja-x,Naranja X,TARJETA_CREDITO",
                    "naranja-x,Naranja X Débito,TARJETA_DEBITO"))));

            assertEquals(List.of("línea 3: id \"naranja-x\" repetido, ya está en la línea 2"), excepcion.errores());
        }

        @Test
        @DisplayName("el archivo de ejemplo del proyecto se lee sin errores")
        void archivoDeEjemplo() throws IOException, URISyntaxException {
            assertEquals(3, lector.leer(recurso("/medios-de-pago-ejemplo.csv")).size());
        }
    }
}
