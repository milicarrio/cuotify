package com.cuotify.infraestructura.csv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Emisor;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.TipoMedioDePago;
import java.io.IOException;
import java.io.StringReader;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Lectores de los catálogos. Las reglas comunes (BOM, comentarios, encabezado,
 * todo o nada) ya las cubre {@link LectorCsvBeneficiosTest}, porque todos los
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
        @DisplayName("lee id, nombre, tipo, emisor y red; la red queda vacía en una billetera")
        void leeMedios() throws IOException {
            List<MedioDePago> medios = lector.leer(new StringReader(csv(
                    LectorCsvMediosDePago.ENCABEZADO,
                    "naranja-x,Naranja X,TARJETA_CREDITO,naranja-x,VISA",
                    "mercado-pago,Mercado Pago,BILLETERA_VIRTUAL,mercado-pago,")));

            assertEquals(List.of(
                    new MedioDePago("naranja-x", "Naranja X", TipoMedioDePago.TARJETA_CREDITO, "naranja-x", Red.VISA),
                    new MedioDePago("mercado-pago", "Mercado Pago", TipoMedioDePago.BILLETERA_VIRTUAL, "mercado-pago",
                            null)), medios);
        }

        @Test
        @DisplayName("rechaza un tipo desconocido y lista los válidos")
        void tipoDesconocido() {
            var excepcion = assertThrows(ArchivoCsvInvalidoException.class, () -> lector.leer(new StringReader(csv(
                    LectorCsvMediosDePago.ENCABEZADO,
                    "naranja-x,Naranja X,CREDITO,naranja-x,VISA"))));

            assertEquals(List.of("línea 2: tipo \"CREDITO\" desconocido, "
                    + "se espera TARJETA_CREDITO, TARJETA_DEBITO, BILLETERA_VIRTUAL"), excepcion.errores());
        }

        @Test
        @DisplayName("rechaza ids repetidos")
        void idRepetido() {
            var excepcion = assertThrows(ArchivoCsvInvalidoException.class, () -> lector.leer(new StringReader(csv(
                    LectorCsvMediosDePago.ENCABEZADO,
                    "naranja-x,Naranja X,TARJETA_CREDITO,naranja-x,VISA",
                    "naranja-x,Naranja X Débito,TARJETA_DEBITO,naranja-x,VISA"))));

            assertEquals(List.of("línea 3: id \"naranja-x\" repetido, ya está en la línea 2"), excepcion.errores());
        }

        @Test
        @DisplayName("las reglas de la red llegan con el número de línea")
        void reglasDeLaRed() {
            var excepcion = assertThrows(ArchivoCsvInvalidoException.class, () -> lector.leer(new StringReader(csv(
                    LectorCsvMediosDePago.ENCABEZADO,
                    "galicia,Galicia Débito,TARJETA_DEBITO,galicia,",
                    "mercado-pago,Mercado Pago,BILLETERA_VIRTUAL,mercado-pago,VISA",
                    "galicia-credito,Galicia Crédito,TARJETA_CREDITO,galicia,MAESTRO"))));

            assertEquals(List.of(
                    "línea 2: una tarjeta tiene que tener red",
                    "línea 3: una billetera virtual no tiene red",
                    "línea 4: red \"MAESTRO\" desconocido, se espera VISA, MASTERCARD, AMERICAN_EXPRESS, CABAL"),
                    excepcion.errores());
        }

        @Test
        @DisplayName("con el catálogo de emisores, informa un emisor que no existe")
        void emisorDesconocido() {
            var conEmisores = new LectorCsvMediosDePago(Set.of("galicia"));

            var excepcion = assertThrows(ArchivoCsvInvalidoException.class, () -> conEmisores.leer(new StringReader(csv(
                    LectorCsvMediosDePago.ENCABEZADO,
                    "galicia,Galicia Débito,TARJETA_DEBITO,galcia,VISA"))));

            assertEquals(List.of("línea 2: emisor \"galcia\" no está en el catálogo de emisores"), excepcion.errores());
        }

        @Test
        @DisplayName("el archivo de ejemplo del proyecto se lee sin errores")
        void archivoDeEjemplo() throws IOException, URISyntaxException {
            assertEquals(4, lector.leer(recurso("/medios-de-pago-ejemplo.csv")).size());
        }
    }

    @Nested
    @DisplayName("emisores")
    class Emisores {

        private final LectorCsvEmisores lector = new LectorCsvEmisores();

        @Test
        @DisplayName("lee id y nombre")
        void leeEmisores() throws IOException {
            List<Emisor> emisores = lector.leer(new StringReader(csv(
                    LectorCsvEmisores.ENCABEZADO,
                    "galicia,Banco Galicia")));

            assertEquals(List.of(new Emisor("galicia", "Banco Galicia")), emisores);
        }

        @Test
        @DisplayName("rechaza ids repetidos")
        void idRepetido() {
            var excepcion = assertThrows(ArchivoCsvInvalidoException.class, () -> lector.leer(new StringReader(csv(
                    LectorCsvEmisores.ENCABEZADO,
                    "galicia,Banco Galicia",
                    "galicia,Galicia"))));

            assertEquals(List.of("línea 3: id \"galicia\" repetido, ya está en la línea 2"), excepcion.errores());
        }

        @Test
        @DisplayName("el archivo de ejemplo del proyecto se lee sin errores")
        void archivoDeEjemplo() throws IOException, URISyntaxException {
            assertEquals(3, lector.leer(recurso("/emisores-ejemplo.csv")).size());
        }
    }
}
