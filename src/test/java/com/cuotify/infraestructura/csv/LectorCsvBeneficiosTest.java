package com.cuotify.infraestructura.csv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cuotify.dominio.Alcance;
import com.cuotify.dominio.Beneficio;
import com.cuotify.dominio.BeneficioCuotas;
import com.cuotify.dominio.BeneficioDescuento;
import com.cuotify.dominio.Comercio;
import com.cuotify.dominio.Emisor;
import com.cuotify.dominio.MedioDePago;
import com.cuotify.dominio.Red;
import com.cuotify.dominio.Relevamiento;
import com.cuotify.dominio.Suscripcion;
import com.cuotify.dominio.TipoMedioDePago;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LectorCsvBeneficiosTest {

    private static final String ENCABEZADO = LectorCsvBeneficios.ENCABEZADO;

    private final LectorCsvBeneficios lector = new LectorCsvBeneficios();

    private List<Beneficio> leer(String... lineas) throws IOException {
        return lector.leer(new StringReader(String.join("\n", lineas)));
    }

    /** Lee esperando que falle, y devuelve los errores informados. */
    private List<String> erroresAlLeer(String... lineas) {
        return assertThrows(ArchivoCsvInvalidoException.class, () -> leer(lineas)).errores();
    }

    @Nested
    @DisplayName("líneas válidas")
    class LineasValidas {

        @Test
        @DisplayName("lee un descuento con tope y días")
        void leeDescuentoConTopeYDias() throws IOException {
            List<Beneficio> beneficios = leer(ENCABEZADO,
                    "DESCUENTO,carrefour,naranja-x,,,,30,6000,,MIE|VIE,01/12/2026,31/12/2026");

            BeneficioDescuento descuento = assertInstanceOf(BeneficioDescuento.class, beneficios.get(0));
            assertEquals("carrefour", descuento.condiciones().comercioId());
            assertEquals("naranja-x", descuento.condiciones().alcance().medioDePagoId());
            assertEquals(new BigDecimal("30"), descuento.porcentajeDescuento());
            assertEquals(new BigDecimal("6000.00"), descuento.topeReintegro());
            assertEquals(EnumSet.of(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), descuento.condiciones().diasAplicables());
            assertEquals(LocalDate.of(2026, 12, 1), descuento.condiciones().vigenciaDesde());
            assertEquals(LocalDate.of(2026, 12, 31), descuento.condiciones().vigenciaHasta());
        }

        @Test
        @DisplayName("un descuento sin tope ni días queda sin tope y para todos los días")
        void leeDescuentoSinTopeNiDias() throws IOException {
            List<Beneficio> beneficios = leer(ENCABEZADO,
                    "DESCUENTO,carrefour,mercado-pago,,,,15,,,,01/12/2026,31/12/2026");

            BeneficioDescuento descuento = assertInstanceOf(BeneficioDescuento.class, beneficios.get(0));
            assertNull(descuento.topeReintegro());
            assertEquals(EnumSet.allOf(DayOfWeek.class), descuento.condiciones().diasAplicables());
        }

        @Test
        @DisplayName("lee cuotas sin interés")
        void leeCuotas() throws IOException {
            List<Beneficio> beneficios = leer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026");

            BeneficioCuotas cuotas = assertInstanceOf(BeneficioCuotas.class, beneficios.get(0));
            assertEquals(6, cuotas.cantidadCuotas());
        }

        @Test
        @DisplayName("tolera espacios alrededor de los campos")
        void toleraEspacios() throws IOException {
            List<Beneficio> beneficios = leer(ENCABEZADO,
                    "DESCUENTO , carrefour , naranja-x ,,,, 30 , , , MIE | VIE , 01/12/2026 , 31/12/2026");

            assertEquals(1, beneficios.size());
        }

        @Test
        @DisplayName("ignora líneas en blanco y comentarios, antes y después del encabezado")
        void ignoraBlancosYComentarios() throws IOException {
            List<Beneficio> beneficios = leer(
                    "# datos de prueba",
                    "",
                    ENCABEZADO,
                    "# un comentario en el medio",
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026",
                    "   ",
                    "");

            assertEquals(1, beneficios.size());
        }

        @Test
        @DisplayName("quita la marca BOM que agrega Excel al principio")
        void quitaElBom() throws IOException {
            List<Beneficio> beneficios = leer('﻿' + ENCABEZADO,
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026");

            assertEquals(1, beneficios.size());
        }

        @Test
        @DisplayName("un archivo con solo el encabezado da una lista vacía")
        void soloEncabezado() throws IOException {
            assertTrue(leer(ENCABEZADO).isEmpty());
        }

        @Test
        @DisplayName("el archivo de ejemplo del proyecto se lee sin errores")
        void archivoDeEjemplo() throws IOException, URISyntaxException {
            Path ejemplo = Path.of(getClass().getResource("/beneficios-ejemplo.csv").toURI());

            List<Beneficio> beneficios = lector.leer(ejemplo);

            assertEquals(7, beneficios.size());
            // Los datos son inventados, y la fuente lo dice: ninguna apunta a una promo real.
            assertTrue(beneficios.stream().map(Beneficio::relevamiento)
                    .allMatch(r -> r.fuente() == null || r.fuente().equals("ejemplo ficticio")));
        }
    }

    @Nested
    @DisplayName("a qué medios aplica")
    class AQueMediosAplica {

        @Test
        @DisplayName("un medio puntual")
        void medioPuntual() throws IOException {
            Beneficio beneficio = leer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026").get(0);

            assertEquals(Alcance.delMedio("naranja-x"), beneficio.condiciones().alcance());
        }

        @Test
        @DisplayName("todos los medios de un emisor")
        void todosLosDeUnEmisor() throws IOException {
            Beneficio beneficio = leer(ENCABEZADO, "CUOTAS,carrefour,,galicia,,,,,6,,01/12/2026,31/12/2026").get(0);

            assertEquals(Alcance.delEmisor("galicia"), beneficio.condiciones().alcance());
        }

        @Test
        @DisplayName("una combinación de emisor, red y tipo de medio")
        void criteriosCombinados() throws IOException {
            Beneficio beneficio = leer(ENCABEZADO,
                    "CUOTAS,carrefour,,galicia,VISA,TARJETA_CREDITO,,,6,,01/12/2026,31/12/2026").get(0);

            assertEquals(new Alcance(null, "galicia", Red.VISA, TipoMedioDePago.TARJETA_CREDITO),
                    beneficio.condiciones().alcance());
        }

        @Test
        @DisplayName("las reglas del alcance llegan con el número de línea")
        void reglasDelAlcance() {
            assertEquals(List.of("línea 2: el alcance tiene que indicar al menos un criterio"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,carrefour,,,,,,,6,,01/12/2026,31/12/2026"));
            assertEquals(List.of("línea 2: un alcance con un medio de pago puntual no lleva otros criterios"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,galicia,,,,,6,,01/12/2026,31/12/2026"));
        }

        @Test
        @DisplayName("informa una red o un tipo de medio desconocidos, con los valores válidos")
        void valoresDesconocidos() {
            assertEquals(List.of("línea 2: red \"MAESTRO\" desconocido, se espera VISA, MASTERCARD, AMERICAN_EXPRESS, CABAL"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,carrefour,,,MAESTRO,,,,6,,01/12/2026,31/12/2026"));
            assertEquals(List.of("línea 2: tipo_medio \"CREDITO\" desconocido, "
                            + "se espera TARJETA_CREDITO, TARJETA_DEBITO, BILLETERA_VIRTUAL"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,carrefour,,,,CREDITO,,,6,,01/12/2026,31/12/2026"));
        }
    }

    @Nested
    @DisplayName("fechas")
    class Fechas {

        @ParameterizedTest(name = "rechaza \"{0}\"")
        @ValueSource(strings = {"2026-12-01", "01-12-2026", "1/12/2026", "01/1/2026", "31/02/2026", "32/12/2026", "01/13/2026"})
        @DisplayName("solo acepta dd/mm/aaaa con fechas que existen")
        void rechazaFechasInvalidas(String fecha) {
            List<String> errores = erroresAlLeer(ENCABEZADO,
                    "CUOTAS,carrefour,naranja-x,,,,,,6,," + fecha + ",31/12/2026");

            assertEquals(List.of("línea 2: fecha desde \"" + fecha + "\" inválida, se espera dd/mm/aaaa"), errores);
        }

        @Test
        @DisplayName("acepta el 29 de febrero en un año bisiesto")
        void aceptaBisiesto() throws IOException {
            assertEquals(1, leer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,,,6,,29/02/2028,01/03/2028").size());
        }
    }

    @Nested
    @DisplayName("fuente y fecha de relevamiento")
    class FuenteYRelevamiento {

        /** Con las dos primeras columnas opcionales y sin la última (minimo). */
        private static final String CON_RELEVAMIENTO = ENCABEZADO + ",fuente,relevado";

        private Relevamiento relevamientoDe(String linea) throws IOException {
            return leer(CON_RELEVAMIENTO, linea).get(0).relevamiento();
        }

        @Test
        @DisplayName("lee la fuente y la fecha")
        void leeAmbas() throws IOException {
            assertEquals(new Relevamiento("https://ejemplo.com/promos", LocalDate.of(2026, 11, 28)), relevamientoDe(
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,https://ejemplo.com/promos,28/11/2026"));
        }

        @Test
        @DisplayName("cada una es opcional, y vacías dan SIN_DATOS")
        void opcionales() throws IOException {
            assertEquals(new Relevamiento("folleto del súper", null), relevamientoDe(
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,folleto del súper,"));
            assertEquals(new Relevamiento(null, LocalDate.of(2026, 11, 28)), relevamientoDe(
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,,28/11/2026"));
            assertEquals(Relevamiento.SIN_DATOS, relevamientoDe(
                    "DESCUENTO,carrefour,naranja-x,,,,30,,,,01/12/2026,31/12/2026,,"));
        }

        @Test
        @DisplayName("un archivo sin esas columnas en el encabezado carga igual, sin datos de relevamiento")
        void archivoSinLasColumnas() throws IOException {
            List<Beneficio> beneficios = leer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026");

            assertEquals(Relevamiento.SIN_DATOS, beneficios.get(0).relevamiento());
        }

        @Test
        @DisplayName("con el encabezado viejo, una línea con las columnas nuevas es un error")
        void encabezadoViejoLineaNueva() {
            assertEquals(List.of("línea 2: se esperan 12 columnas y hay 14 "
                            + "(¿una coma de más, o un decimal con coma en vez de punto?)"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,ejemplo,"));
        }

        @Test
        @DisplayName("la fecha de relevamiento tiene el mismo formato que las demás")
        void fechaInvalida() {
            assertEquals(List.of("línea 2: fecha relevado \"2026-11-28\" inválida, se espera dd/mm/aaaa"),
                    erroresAlLeer(CON_RELEVAMIENTO,
                            "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,,2026-11-28"));
        }

        @Test
        @DisplayName("una fuente con comas se informa como columnas de más")
        void fuenteConComas() {
            List<String> errores = erroresAlLeer(CON_RELEVAMIENTO,
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,web del banco, sección promos,");

            assertEquals(1, errores.size());
            assertTrue(errores.get(0).startsWith("línea 2: se esperan 14 columnas y hay 15"), errores.get(0));
        }
    }

    @Nested
    @DisplayName("compra mínima")
    class CompraMinima {

        private static final String COMPLETO = ENCABEZADO + ",fuente,relevado,minimo";

        @Test
        @DisplayName("lee el monto mínimo; vacío es sin mínimo")
        void leeElMinimo() throws IOException {
            List<Beneficio> beneficios = leer(COMPLETO,
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,,,20000",
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,,,");

            assertEquals(new BigDecimal("20000"), beneficios.get(0).condiciones().montoMinimo());
            assertNull(beneficios.get(1).condiciones().montoMinimo());
        }

        @Test
        @DisplayName("sin la columna en el encabezado, no hay mínimo")
        void sinLaColumna() throws IOException {
            assertNull(leer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026")
                    .get(0).condiciones().montoMinimo());
        }

        @Test
        @DisplayName("un mínimo que no es número, o negativo, es un error con su línea")
        void minimoInvalido() {
            assertEquals(List.of("línea 2: minimo \"veinte mil\" no es un número",
                            "línea 3: el monto mínimo de compra no puede ser negativo"),
                    erroresAlLeer(COMPLETO,
                            "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,,,veinte mil",
                            "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,,,-1"));
        }

        @Test
        @DisplayName("las columnas opcionales van en orden: no se puede saltear una")
        void noSePuedeSaltearUnaOpcional() {
            List<String> errores = erroresAlLeer(ENCABEZADO + ",fuente,minimo");

            assertEquals(1, errores.size());
            assertTrue(errores.get(0).startsWith("línea 1: encabezado inesperado"), errores.get(0));
        }
    }

    @Nested
    @DisplayName("suscripción requerida")
    class SuscripcionRequerida {

        private static final String COMPLETO = ENCABEZADO + "," + LectorCsvBeneficios.COLUMNAS_OPCIONALES;

        @Test
        @DisplayName("lee la suscripción; vacía es que no pide ninguna")
        void leeLaSuscripcion() throws IOException {
            List<Beneficio> beneficios = leer(COMPLETO,
                    "DESCUENTO,carrefour,,naranja-x,,,25,,,MAR,01/12/2026,31/12/2026,,,,plan-turbo",
                    "DESCUENTO,carrefour,,naranja-x,,,25,,,MAR,01/12/2026,31/12/2026,,,,");

            assertEquals("plan-turbo", beneficios.get(0).condiciones().suscripcionRequerida());
            assertNull(beneficios.get(1).condiciones().suscripcionRequerida());
        }

        @Test
        @DisplayName("un archivo cuyo encabezado termina en minimo carga igual, sin suscripciones")
        void sinLaColumna() throws IOException {
            assertNull(leer(ENCABEZADO + ",fuente,relevado,minimo",
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,,,20000")
                    .get(0).condiciones().suscripcionRequerida());
        }
    }

    @Nested
    @DisplayName("líneas con errores")
    class LineasConErrores {

        @Test
        @DisplayName("informa todos los errores juntos, con el número de línea del archivo, y no carga nada")
        void informaTodosLosErrores() {
            List<String> errores = erroresAlLeer(
                    "# comentario: cuenta como línea 1",
                    ENCABEZADO,
                    "DESCUENTO,carrefour,naranja-x,,,,130,,,,01/12/2026,31/12/2026",
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026",
                    "CUOTA,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026",
                    "DESCUENTO,carrefour,naranja-x,,,,10,,,MIERCOLES,01/12/2026,31/12/2026");

            assertEquals(List.of(
                    "línea 3: el porcentaje de descuento debe estar entre 0 y 100",
                    "línea 5: tipo \"CUOTA\" desconocido, se espera DESCUENTO o CUOTAS",
                    "línea 6: día \"MIERCOLES\" desconocido, se espera LUN, MAR, MIE, JUE, VIE, SAB o DOM"),
                    errores);
        }

        @Test
        @DisplayName("detecta columnas de más o de menos, y sugiere la causa típica")
        void cantidadDeColumnas() {
            // "12,5" con coma decimal agrega una columna
            List<String> errores = erroresAlLeer(ENCABEZADO,
                    "DESCUENTO,carrefour,naranja-x,,,,12,5,,,,01/12/2026,31/12/2026");

            assertEquals(1, errores.size());
            assertTrue(errores.get(0).startsWith("línea 2: se esperan 12 columnas y hay 13"));
        }

        @Test
        @DisplayName("un descuento no puede traer cuotas")
        void descuentoConCuotas() {
            assertEquals(List.of("línea 2: cuotas tiene que quedar vacía en un beneficio DESCUENTO"),
                    erroresAlLeer(ENCABEZADO, "DESCUENTO,carrefour,naranja-x,,,,10,,6,,01/12/2026,31/12/2026"));
        }

        @Test
        @DisplayName("unas cuotas no pueden traer porcentaje ni tope")
        void cuotasConPorcentaje() {
            assertEquals(List.of("línea 2: porcentaje tiene que quedar vacía en un beneficio CUOTAS"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,10,,6,,01/12/2026,31/12/2026"));
            assertEquals(List.of("línea 2: tope tiene que quedar vacía en un beneficio CUOTAS"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,,500,6,,01/12/2026,31/12/2026"));
        }

        @Test
        @DisplayName("informa campos obligatorios que faltan")
        void camposObligatorios() {
            assertEquals(List.of("línea 2: falta comercio_id"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,,naranja-x,,,,,,6,,01/12/2026,31/12/2026"));
            assertEquals(List.of("línea 2: falta porcentaje"),
                    erroresAlLeer(ENCABEZADO, "DESCUENTO,carrefour,naranja-x,,,,,,,,01/12/2026,31/12/2026"));
            assertEquals(List.of("línea 2: falta cuotas"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,,,,,01/12/2026,31/12/2026"));
        }

        @Test
        @DisplayName("informa números mal escritos")
        void numerosInvalidos() {
            assertEquals(List.of("línea 2: porcentaje \"diez\" no es un número"),
                    erroresAlLeer(ENCABEZADO, "DESCUENTO,carrefour,naranja-x,,,,diez,,,,01/12/2026,31/12/2026"));
            assertEquals(List.of("línea 2: cuotas \"6.5\" no es un número entero"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,,,6.5,,01/12/2026,31/12/2026"));
        }

        @Test
        @DisplayName("las reglas del dominio llegan con el número de línea")
        void reglasDelDominio() {
            assertEquals(List.of("línea 2: las cuotas sin interés tienen que ser al menos 2"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,,,1,,01/12/2026,31/12/2026"));
            assertEquals(List.of("línea 2: la vigenciaHasta no puede ser anterior a la vigenciaDesde"),
                    erroresAlLeer(ENCABEZADO, "CUOTAS,carrefour,naranja-x,,,,,,6,,31/12/2026,01/12/2026"));
        }
    }

    @Nested
    @DisplayName("referencias a los catálogos")
    class Catalogos {

        private final LectorCsvBeneficios conCatalogos =
                new LectorCsvBeneficios(Set.of("carrefour"), Set.of("naranja-x"), Set.of("galicia"), Set.of("plan-turbo"));

        private List<String> erroresConCatalogos(String... lineas) {
            return assertThrows(ArchivoCsvInvalidoException.class,
                    () -> conCatalogos.leer(new StringReader(String.join("\n", lineas)))).errores();
        }

        @Test
        @DisplayName("acepta beneficios que apuntan a ids que existen")
        void idsConocidos() throws IOException {
            List<Beneficio> beneficios = conCatalogos.leer(new StringReader(String.join("\n", ENCABEZADO,
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026")));

            assertEquals(1, beneficios.size());
        }

        @Test
        @DisplayName("informa con su línea cada comercio o medio que no está en el catálogo")
        void idsDesconocidos() {
            List<String> errores = erroresConCatalogos(ENCABEZADO,
                    "CUOTAS,carrefour,narnaja-x,,,,,,6,,01/12/2026,31/12/2026",
                    "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026",
                    "CUOTAS,jumbo,naranja-x,,,,,,6,,01/12/2026,31/12/2026");

            assertEquals(List.of(
                    "línea 2: medio de pago \"narnaja-x\" no está en el catálogo de medios de pago",
                    "línea 4: comercio \"jumbo\" no está en el catálogo de comercios"), errores);
        }

        @Test
        @DisplayName("informa un emisor que no está en el catálogo")
        void emisorDesconocido() {
            assertEquals(List.of("línea 2: emisor \"galcia\" no está en el catálogo de emisores"),
                    erroresConCatalogos(ENCABEZADO, "CUOTAS,carrefour,,galcia,,,,,6,,01/12/2026,31/12/2026"));
        }

        @Test
        @DisplayName("informa una suscripción que no está en el catálogo")
        void suscripcionDesconocida() {
            assertEquals(List.of("línea 2: suscripción \"plan-trubo\" no está en el catálogo de suscripciones"),
                    erroresConCatalogos(ENCABEZADO + "," + LectorCsvBeneficios.COLUMNAS_OPCIONALES,
                            "CUOTAS,carrefour,naranja-x,,,,,,6,,01/12/2026,31/12/2026,,,,plan-trubo"));
        }

        @Test
        @DisplayName("los archivos de ejemplo del proyecto son coherentes entre sí")
        void ejemplosCoherentes() throws IOException, URISyntaxException {
            Set<String> comercios = new LectorCsvComercios().leer(recurso("/comercios-ejemplo.csv")).stream()
                    .map(Comercio::id).collect(Collectors.toSet());
            Set<String> emisores = new LectorCsvEmisores().leer(recurso("/emisores-ejemplo.csv")).stream()
                    .map(Emisor::id).collect(Collectors.toSet());
            Set<String> medios = new LectorCsvMediosDePago(emisores).leer(recurso("/medios-de-pago-ejemplo.csv"))
                    .stream().map(MedioDePago::id).collect(Collectors.toSet());

            Set<String> suscripciones = new LectorCsvSuscripciones().leer(recurso("/suscripciones-ejemplo.csv"))
                    .stream().map(Suscripcion::id).collect(Collectors.toSet());

            assertEquals(7, new LectorCsvBeneficios(comercios, medios, emisores, suscripciones)
                    .leer(recurso("/beneficios-ejemplo.csv")).size());
        }

        private Path recurso(String nombre) throws URISyntaxException {
            return Path.of(getClass().getResource(nombre).toURI());
        }
    }

    @Nested
    @DisplayName("archivo")
    class Archivo {

        @Test
        @DisplayName("rechaza un archivo vacío")
        void archivoVacio() {
            assertEquals(List.of("el archivo está vacío, falta el encabezado"), erroresAlLeer(""));
        }

        @Test
        @DisplayName("rechaza un encabezado distinto y no sigue leyendo")
        void encabezadoIncorrecto() {
            List<String> errores = erroresAlLeer(
                    "tipo,comercio,medio,porcentaje,tope,cuotas,dias,desde,hasta",
                    "esta línea ni se mira");

            assertEquals(1, errores.size());
            assertTrue(errores.get(0).startsWith("línea 1: encabezado inesperado"));
            assertTrue(errores.get(0).endsWith("(las últimas columnas, fuente,relevado,minimo,suscripcion, son opcionales)"),
                    errores.get(0));
        }

        @Test
        @DisplayName("el mensaje de la excepción lista todos los errores")
        void mensajeDeLaExcepcion() {
            var excepcion = assertThrows(ArchivoCsvInvalidoException.class, () -> leer(ENCABEZADO,
                    "CUOTAS,carrefour,naranja-x,,,,,,1,,01/12/2026,31/12/2026",
                    "CUOTAS,carrefour,naranja-x,,,,,,0,,01/12/2026,31/12/2026"));

            assertTrue(excepcion.getMessage().contains("2 error(es)"));
            assertTrue(excepcion.getMessage().contains("línea 2:"));
            assertTrue(excepcion.getMessage().contains("línea 3:"));
            assertFalse(excepcion.errores().isEmpty());
        }
    }
}
