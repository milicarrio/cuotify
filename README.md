# Cuotify

[![CI](https://github.com/milicarrio/cuotify/actions/workflows/ci.yml/badge.svg)](https://github.com/milicarrio/cuotify/actions/workflows/ci.yml)

**[Demo online](https://cuotify-haer.onrender.com/)** · está en el plan gratis de
Render: si estuvo un rato sin visitas, la primera carga tarda unos 30 segundos en
despertar.

Comparador de beneficios de tarjetas y billeteras virtuales para Córdoba, Argentina.

Responde una pregunta concreta: **dada una compra en un comercio, ¿con cuál de mis
medios de pago me conviene pagar?**

## English summary

Cuotify answers one question for shoppers in Córdoba, Argentina: given a purchase
at a store, which of my cards or digital wallets should I pay with? It compares
percentage discounts with interest-free installments by bringing installments to
present value at a configurable monthly rate, so every option is ranked in today's pesos.
Built with **Java 21, Spring Boot, PostgreSQL, Flyway, Docker, GitHub Actions and Render**.
Key decisions: the domain and use cases are plain Java, with layer rules enforced by
ArchUnit on every build; money is `BigDecimal`; benefits are a sealed interface, so the
compiler checks every `switch` over them; and data comes from CSV or PostgreSQL behind
the same interfaces, validated at startup, so a bad promotion fails CI before it ships.

## Probalo online

- **[La página de prueba](https://cuotify-haer.onrender.com/)**: elegís comercio,
  monto y medios de pago, y ves el ranking.
- **[Swagger UI](https://cuotify-haer.onrender.com/swagger-ui.html)**: la API
  documentada, para probarla con "Try it out".

Está en el plan gratis de Render, que apaga la app después de 15 minutos sin
visitas: **la primera carga puede tardar unos 30 segundos** mientras arranca.
Las siguientes son inmediatas.

Muestra **promociones reales** de supermercados de Córdoba, relevadas a mano en
diciembre de 2026 desde las apps de Mercado Pago, Naranja X y Personal Pay. Cada
una dice de dónde salió y cuándo se chequeó, pero las promos cambian seguido:
verificalas antes de pagar. La compra mínima y las promos que piden una
suscripción (como el Plan Turbo de Naranja X) se tienen en cuenta. Las
condiciones que el modelo todavía no cubre (pagar con QR, usar la promo una vez
por semana) están anotadas en
[`beneficios-cordoba.csv`](src/main/resources/beneficios-cordoba.csv), y la promo
solo en productos seleccionados no se carga, porque daría un resultado engañoso.

## El problema

Una compra de $60.000 en el súper. Con una tarjeta hay 10% de descuento; con otra,
6 cuotas sin interés. ¿Cuál conviene?

El descuento ahorra $6.000 hoy. Las cuotas no bajan el precio, pero permiten pagar
más tarde, y con inflación la plata de mañana vale menos que la de hoy. Para poder
compararlos, Cuotify trae las cuotas a **valor presente** con una tasa mensual
configurable:

| Tasa mensual | Ahorro con 10% de descuento | Ahorro con 6 cuotas sin interés | Conviene |
|---|---|---|---|
| 4% | $6.000,00 | $7.578,63 | las cuotas |
| 1% | $6.000,00 | $2.045,24 | el descuento |

La misma compra cambia de respuesta según la tasa. Por eso la tasa es un parámetro
y no un número fijo en el código.

## Estado

Funciona como API REST con Spring Boot. Los datos pueden salir de archivos CSV
cargados en memoria o de PostgreSQL; la API responde lo mismo con cualquiera de
los dos.

## Cómo correrlo

**Con Docker** (PostgreSQL y la app, sin instalar nada más):

```sh
docker compose up --build
```

**Solo con Java 21**, con los datos de los CSV y sin base de datos. No hace falta
instalar Maven: el proyecto trae el Maven Wrapper.

```sh
./mvnw spring-boot:run        # Linux / macOS (en Windows: .\mvnw.cmd spring-boot:run)
./mvnw test                   # los tests
```

Los tests contra PostgreSQL usan [Testcontainers](https://testcontainers.com/):
levantan un Postgres real en un contenedor. Sin Docker andando se saltean en la
máquina local; en el CI corren siempre.

Con la app levantada hay dos formas de probarla desde el navegador:

- **[La página de prueba](http://localhost:8080/)**: elegís comercio, monto y tus
  medios de pago, y ves el ranking. Es HTML, CSS y JavaScript sin frameworks, y
  solo llama a la API: el proyecto es de backend, y la página existe para verlo
  funcionar.
- **[Swagger UI](http://localhost:8080/swagger-ui.html)**: documenta cada parámetro
  y la respuesta, y con "Try it out" → "Execute" hace una consulta con datos de
  ejemplo ya cargados. El contrato OpenAPI en JSON está en `/v3/api-docs`.

O desde la terminal:

```sh
curl "http://localhost:8080/api/comparaciones?comercio=carrefour&monto=60000&medios=naranja-x,mercado-pago,galicia&fecha=2026-12-09"
```

## API

`GET /api/comercios`, `GET /api/medios-de-pago`, `GET /api/emisores` y
`GET /api/suscripciones` devuelven los catálogos ordenados por nombre, para armar formularios.

`GET /api/comparaciones`

| Parámetro | Obligatorio | Ejemplo | |
|---|---|---|---|
| `comercio` | sí | `carrefour` | id del catálogo de comercios |
| `monto` | sí | `60000` | con punto decimal |
| `medios` | sí | `naranja-x,mercado-pago` | ids de los medios de pago del usuario |
| `fecha` | no | `2026-12-09` | ISO 8601; por defecto, hoy en hora de Córdoba |
| `tasa` | no | `4` | porcentaje mensual; por defecto, `cuotify.tasa-mensual` |
| `suscripciones` | no | `plan-turbo` | ids de las suscripciones del usuario; por defecto, ninguna |

Respuesta (resumida), del medio más conveniente al menos conveniente:

```json
{
  "comercio": { "id": "carrefour", "nombre": "Carrefour", "rubro": "Supermercado" },
  "monto": 60000, "fecha": "2026-12-09", "tasaMensual": 4,
  "resultados": [
    { "medioDePago": { "id": "mercado-pago", "nombre": "Mercado Pago", "tipo": "BILLETERA_VIRTUAL",
                       "emisorId": "mercado-pago", "red": null },
      "ahorro": 9000.00, "costoEnPesosDeHoy": 51000.00,
      "beneficio": { "tipo": "DESCUENTO", "porcentaje": 15, "tope": null,
                     "alcance": { "medioDePagoId": "mercado-pago" }, "montoMinimo": 20000,
                     "suscripcionRequerida": null,
                     "relevamiento": { "fuente": "ejemplo ficticio", "fecha": "2026-11-28" } } },
    { "medioDePago": { "id": "naranja-x", "nombre": "Naranja X", "tipo": "TARJETA_CREDITO",
                       "emisorId": "naranja-x", "red": "VISA" },
      "ahorro": 7578.63, "costoEnPesosDeHoy": 52421.37,
      "beneficio": { "tipo": "CUOTAS", "cuotas": 6,
                     "alcance": { "medioDePagoId": "naranja-x" } } }
  ]
}
```

`alcance` dice a qué medios aplica la promo, y solo trae los criterios que
filtran: `{ "medioDePagoId": "naranja-x" }` es una promo de esa tarjeta;
`{ "emisorId": "galicia" }`, de todas las del Galicia;
`{ "red": "VISA", "tipoMedio": "TARJETA_CREDITO" }`, de cualquier crédito Visa.

`montoMinimo` es la compra mínima para que la promo aplique, inclusive (`null` si
no tiene): con una compra menor, ese medio queda sin beneficio.

`suscripcionRequerida` es el id de la suscripción que pide la promo, como el Plan
Turbo de Naranja X (`null` si no pide ninguna). La promo solo aplica si ese id
está en el parámetro `suscripciones`; un id que no existe es un 400, no se ignora.

`relevamiento` dice de dónde salió el dato de la promo (texto o URL) y cuándo se
chequeó por última vez. No es la vigencia: sirve para saber qué tan confiable es
la información. Trae solo lo que se conoce, y no aparece si no se conoce nada.

Los errores responden 400 con [`ProblemDetail`](https://www.rfc-editor.org/rfc/rfc9457)
y listan todos los problemas juntos:

```json
{ "status": 400, "title": "Consulta inválida",
  "detail": "comercio \"jumbo\" desconocido; medio de pago \"uala\" desconocido",
  "errores": ["comercio \"jumbo\" desconocido", "medio de pago \"uala\" desconocido"] }
```

## Diseño

### Paquetes

```
com.cuotify
├── dominio/          modelo y reglas de negocio, sin frameworks
├── aplicacion/       casos de uso e interfaces de los repositorios
└── infraestructura/
    ├── csv/          lectura de CSV y repositorios en memoria
    ├── jpa/          entidades JPA y repositorios sobre PostgreSQL
    ├── config/       arma la aplicación: qué implementación usa cada interfaz
    └── web/          API REST: controladores, JSON, errores y documentación OpenAPI
```

Spring Boot solo aparece en `infraestructura` (y en `CuotifyApplication`, el
punto de entrada). El caso de uso no tiene anotaciones: `config/` lo construye
con `new`, igual que sus tests.

Las interfaces de repositorio tienen dos implementaciones: `csv/` por defecto y
`jpa/` con el perfil `postgres`. Se cambia una por otra con una variable de
entorno, sin tocar el dominio ni el caso de uso.

Las dependencias apuntan hacia adentro: `infraestructura` → `aplicacion` →
`dominio`. El dominio y los casos de uso son Java puro: no conocen la
infraestructura ni ningún framework. Esto no es solo una convención:
[`ArquitecturaTest`](src/test/java/com/cuotify/ArquitecturaTest.java) lo
verifica con [ArchUnit](https://www.archunit.org/) en cada build, y si alguien
rompe una regla, el build falla indicando la clase y la línea.

### Decisiones y por qué

**El dinero va en `BigDecimal`.** `double` no puede representar exactamente valores
como 0,1, y en cálculos de plata esos errores de redondeo se acumulan.

**`Beneficio` es una sealed interface.** Tiene dos implementaciones, ambas records
inmutables: `BeneficioDescuento` (porcentaje con tope de reintegro opcional) y
`BeneficioCuotas`. Como la jerarquía es cerrada, los `switch` sobre un `Beneficio`
son exhaustivos y no necesitan `default`: si se agrega un tipo nuevo, el compilador
marca cada lugar que no lo contempla. Eso pasa en tres lugares: el cálculo del
ahorro, el desempate del comparador y la conversión a JSON.

**Todo se mide en una sola escala: pesos de hoy.** `CalculadoraDeAhorro` convierte
cualquier beneficio en su ahorro a valor presente. Supuesto: pagar de contado es
pagar hoy, y la primera cuota se paga a un mes. El cálculo vive en una clase aparte,
y no en cada beneficio, porque la tasa es un dato de la comparación y no del
beneficio: un descuento recibiría una tasa que no usa.

**Composición antes que herencia.** Comercio, medio de pago, días de la semana y
vigencia son comunes a los dos tipos de beneficio. Viven en el record `Condiciones`,
que cada beneficio compone. Los records no pueden heredar de una clase, y así las
reglas de aplicabilidad están escritas en un solo lugar.

**Una promo dice a quién le aplica, no una lista de tarjetas.** Las promos
reales se publican por tarjeta ("solo con Mercado Pago"), por emisor ("todas las
del Galicia"), por red ("crédito Visa") o combinando criterios ("crédito Visa del
Galicia"). El record `Alcance` tiene esos criterios, todos opcionales, y un medio
de pago entra si cumple todos los que están completos: es el patrón
*Specification*. Una sealed interface con un caso por criterio no podía expresar
las combinaciones. Agregarlo no cambió el comparador ni el caso de uso: solo
cambió la pregunta "¿este beneficio es de este medio?", que ya vivía en un solo
lugar.

**Emisores en un catálogo, redes en un enum.** Los emisores (bancos, fintechs,
billeteras) aparecen seguido, así que son datos: se agregan editando un CSV o la
base, sin recompilar. Las redes casi nunca cambian, así que son un enum y el
compilador ayuda. Se dice "emisor" y no "banco" porque muchas promos las dan
Naranja X o Mercado Pago: así todo medio de pago tiene uno.

**El comparador no guarda estado.** Recibe la calculadora por constructor y los
beneficios en cada llamada, para que quien lo use pueda traer de la base de datos
solo los beneficios del comercio de la compra. Cada medio de pago se queda con el
beneficio que más ahorra; los beneficios no se acumulan. Si un descuento y unas
cuotas ahorran lo mismo, gana el descuento: su ahorro es seguro, mientras que el de
las cuotas depende de la tasa supuesta.

**Los tests no repiten el cálculo que prueban.** El código calcula el valor presente
sumando cuota por cuota. Los tests lo verifican contra la fórmula cerrada de
anualidad, la misma que usa la función `VA` de Excel. Si dos caminos distintos
llegan al mismo número, el test prueba algo de verdad.

**Los casos de uso hablan con interfaces, no con archivos.** `CompararMediosDePago`
pide comercios, medios de pago y beneficios a través de interfaces de repositorio
definidas en `aplicacion`. Las implementa la infraestructura dos veces, con CSV
en memoria y con PostgreSQL, y el caso de uso no se enteró: cuando se agregó la
base, no cambió ni una línea de él ni del dominio. "Hoy" sale de un `Clock` inyectado, para que los tests fijen la fecha.

**Buscar y listar son interfaces distintas.** El caso de uso busca comercios y
medios por id; la página necesita listarlos. En vez de agregar `todos()` a los
repositorios, listar está en otra interfaz, `Catalogos`: el caso de uso no
depende de métodos que no usa (segregación de interfaces, la "I" de SOLID). El
controlador de catálogos la usa directo, sin un caso de uso en el medio, porque
listar no tiene reglas: una clase que solo pasa la llamada sería una capa vacía.

**La carga de CSV es todo o nada.** Si una línea tiene errores no se carga ninguna,
porque una promo salteada en silencio terminaría en una recomendación equivocada.
Se informan todos los errores juntos, cada uno con su número de línea, para
corregirlos de una vez. Las reglas de negocio no se repiten en el lector: las
validan los constructores del dominio, y el lector solo agrega el número de línea.

**Si los datos están mal, la aplicación no arranca.** Un beneficio que apunta a un
comercio, medio de pago o emisor que no está en los catálogos (por ejemplo, `narnaja-x`)
frena el arranque con el archivo y la línea. Es el equivalente de una foreign key:
sin esa validación, la promo se cargaría y no se aplicaría nunca.

**JPA sin tocar el dominio.** JPA necesita clases con constructor vacío y campos
que pueda completar por reflexión; el dominio son records inmutables. En vez de
adaptar el dominio a JPA, las entidades son clases aparte en `jpa/`, y cada una
sabe convertirse a su record. Los dos tipos de beneficio comparten una tabla
(herencia `SINGLE_TABLE`), y un `@EntityGraph` trae los días en la misma consulta
para evitar el problema N+1.

**El esquema lo maneja Flyway, no Hibernate.** Las tablas salen de scripts SQL
versionados en [`db/migration`](src/main/resources/db/migration), que quedan en
git como el resto del código. Hibernate solo valida al arrancar que las entidades
coincidan con las tablas. Las reglas del dominio se repiten como `CHECK` y foreign
keys: la base puede recibir datos por caminos que no pasan por Java, y no debe
aceptar un beneficio que el dominio rechazaría. Una migración aplicada no se
edita nunca: Flyway guarda su checksum y se niega a arrancar si cambió. Por eso
las promos por emisor llegaron como una V3 que modifica las tablas, igual que se
haría con una base en producción que ya tiene datos.

**Los tests usan el mismo Postgres que producción.** Con Testcontainers, no con
una base en memoria que lo imita: un test que pasa en H2 puede fallar en Postgres.

**La API no expone el dominio.** El JSON sale de records propios de la capa web,
así el dominio puede cambiar sin romper a quien consume la API. Convertir un
`Beneficio` a JSON es un tercer `switch` exhaustivo: un tipo de beneficio nuevo no
compila hasta tener su JSON.

**Cada formato de fecha, para quien lo usa.** El CSV lo edita una persona, y usa
`dd/mm/aaaa`. La API la consume un programa, y usa ISO 8601 (`2026-12-09`), que
no es ambiguo y entiende cualquier lenguaje. Mostrarla linda es tarea de la
pantalla, no de la API.

**Un 400 es culpa de quien consulta; un 500, nuestra.** Solo los datos de la
consulta que el dominio rechaza se informan como 400. Una
`IllegalArgumentException` cualquiera no se convierte en 400, porque podría ser
un error de programación: durante el desarrollo, un error de configuración de
Spring salía como "consulta inválida", y un test cuida que no vuelva a pasar.

**La documentación de la API sale del código.** [springdoc](https://springdoc.org/)
genera el contrato OpenAPI leyendo el controlador, así que no se desactualiza
como un documento escrito aparte. Las anotaciones agregan lo que el código no
dice: qué significa cada parámetro, un ejemplo con el que la consulta funciona,
y el error 400 con su formato, porque un contrato que no dice qué errores
devuelve está incompleto. Un test verifica que el contrato publicado coincida
con el endpoint. Swagger UI queda prendido porque es un proyecto de
portafolio; en un producto real se suele apagar en producción.

**Lo que decide y lo que informa van separados.** Cada beneficio tiene sus
`Condiciones` (a quién y cuándo aplica), que deciden el resultado, y un
`Relevamiento` (de dónde salió el dato y cuándo se chequeó), que solo se muestra.
Si estuvieran juntos, cualquier cambio en la fuente tocaría la clase que decide si
una promo aplica. La ausencia de datos es `Relevamiento.SIN_DATOS`, nunca `null`.
En la página, una fuente se vuelve link solo si es `http` o `https`: un
`javascript:` cargado en un CSV se ejecutaría al hacer clic.

**No todo lo que dice una promo se modela.** Las condiciones nuevas se eligen
mirando las promos reales relevadas, no por adelantado. Por ejemplo, "solo pagando
con QR" aparece en todas las de Mercado Pago, pero son con dinero disponible, y en
un local la única forma de pagar con el saldo de la billetera es el QR: modelarlo
no cambiaría ningún resultado. Queda anotado en el CSV, y se modelaría si aparece
una promo de **tarjeta** que solo valga pagando con QR.

La compra mínima sí se modeló: decide si una promo aplica, así que es parte de
`Condiciones`, igual que el día o la vigencia. Lo que no se puede modelar con la
consulta actual es un descuento **solo en productos seleccionados**: el ahorro
depende de qué parte del ticket sean esos productos, y eso no lo sabe ni quien
compra al decidir con qué pagar. Mostrar un ahorro "de hasta" rompería el ranking,
que compara ahorros seguros, así que esas promos no se cargan.

**Lo que depende de la compra va en la promo; lo que depende de quien compra,
en la consulta.** Algunas promos piden una suscripción paga, como el Plan Turbo de
Naranja X. Cargarlas como si cualquiera con la tarjeta las tuviera mostraba ahorros
falsos a quien no está suscripto. La compra mínima se decide con la compra (el
monto), así que vive en `Condiciones` y se resuelve sola. La suscripción es de la
persona, no de la compra: no va en `Compra`, sino que quien consulta la declara,
igual que declara qué medios de pago tiene. Sin declarar nada se asume que no tiene
ninguna, que es lo prudente. El costo de la suscripción no se descuenta del ahorro:
si ya la pagás, no cambia con qué te conviene pagar hoy.

**El arranque se midió con los recursos de producción.** El plan gratis de Render
da 0,1 CPU y 512 MB. Con esos mismos límites en Docker
(`--cpus=0.1 --memory=512m`), la app tardaba 217 segundos en responder. La imagen
ahora usa CDS (*Class Data Sharing*): al construirla, la app arranca una vez y
guarda las clases ya cargadas y verificadas, que cada arranque real reutiliza. Junto
con un JIT más simple (`-XX:TieredStopAtLevel=1`), bajó a unos 105 segundos en la
simulación; en Render, que rinde más que el límite estricto de Docker, despierta
en unos 30 segundos.

**El despliegue es código y depende del CI.** La configuración de Render está en
[`render.yaml`](render.yaml), versionada como el resto. Cada push a `main` se
despliega solo si los tests del CI pasaron, y Render no manda tráfico a la versión
nueva hasta que `/actuator/health` responde: si arranca rota, sigue la anterior.
De Actuator se expone solo ese endpoint, porque los demás muestran configuración
interna.

## Formato del CSV

```csv
tipo,comercio_id,medio_de_pago_id,emisor_id,red,tipo_medio,porcentaje,tope,cuotas,dias,desde,hasta,fuente,relevado,minimo,suscripcion
DESCUENTO,carrefour,naranja-x,,,,30,6000,,MIE|VIE,01/12/2026,31/12/2026,ejemplo ficticio,28/11/2026,,
DESCUENTO,cordiez,,galicia,,,20,4000,,JUE|VIE,01/12/2026,15/12/2026,ejemplo ficticio,,20000,
CUOTAS,cordiez,,,VISA,TARJETA_CREDITO,,,3,,01/12/2026,31/12/2026,,,,
DESCUENTO,cordiez,naranja-x,,,,25,,,MAR,01/12/2026,31/12/2026,,,,plan-turbo
```

- `tipo` es `DESCUENTO` o `CUOTAS`. Las columnas que no corresponden al tipo quedan vacías.
- A qué medios aplica: un `medio_de_pago_id` puntual (solo), o una combinación de
  `emisor_id`, `red` y `tipo_medio`. Las vacías no filtran; al menos una va completa.
  En el ejemplo: una tarjeta, todas las del Galicia, cualquier crédito Visa y una
  tarjeta con suscripción.
- `dias`: `LUN`, `MAR`, `MIE`, `JUE`, `VIE`, `SAB`, `DOM`, separados por `|`. Vacío significa todos los días.
- `fuente` (texto o URL, **sin comas**) y `relevado` (cuándo se chequeó el dato)
  son opcionales.
- `minimo`: compra mínima para que la promo aplique, inclusive; vacía si no tiene.
- `suscripcion`: id del catálogo de suscripciones que hay que tener; vacía si la
  promo no pide ninguna.
- Las columnas `fuente`, `relevado`, `minimo` y `suscripcion` también son
  opcionales en el encabezado, en ese orden: un archivo que termina en `hasta`,
  `relevado` o `minimo` carga igual.
- Fechas en `dd/mm/aaaa`, con dos dígitos para día y mes. La vigencia incluye las dos puntas.
- Decimales con punto. Se ignoran las líneas en blanco y las que empiezan con `#`.

Los comercios, los emisores, los medios de pago y las suscripciones tienen sus
propios catálogos, con el mismo estilo y ids que no se pueden repetir:

```csv
id,nombre,rubro
carrefour,Carrefour,Supermercado
```

```csv
id,nombre
galicia,Banco Galicia
```

```csv
id,nombre
plan-turbo,Plan Turbo (Naranja X)
```

```csv
id,nombre,tipo,emisor_id,red
naranja-x,Naranja X,TARJETA_CREDITO,naranja-x,VISA
mercado-pago,Mercado Pago,BILLETERA_VIRTUAL,mercado-pago,
```

`tipo` es `TARJETA_CREDITO`, `TARJETA_DEBITO` o `BILLETERA_VIRTUAL`. `red` es
`VISA`, `MASTERCARD`, `AMERICAN_EXPRESS` o `CABAL`: obligatoria en una tarjeta y
vacía en una billetera.

Hay ejemplos completos en [`src/main/resources/`](src/main/resources/). Sus datos
son inventados: no son promociones reales.

Las promociones **reales** de Córdoba van en archivos aparte (`*-cordoba.csv`), que
se usan con el perfil `cordoba`:

```sh
./mvnw spring-boot:run -Dspring-boot.run.profiles=cordoba
```

Están separadas a propósito: los tests usan los datos de ejemplo, cuyos números no
cambian cuando una promo real vence. Los datos reales igual se verifican en el CI:
un test arranca la app con el perfil `cordoba`, y como la app valida los CSV al
arrancar, una promo mal cargada rompe el build antes de llegar a producción.

## Hoja de ruta

- [x] Integración continua con GitHub Actions
- [x] API REST con Spring Boot
- [x] Persistencia en PostgreSQL, con Docker
- [x] Documentación de la API con OpenAPI y Swagger UI
- [x] Promos por emisor, por red y por tipo de medio, además de por tarjeta
- [x] Página de prueba que consume la API
- [x] Desplegada en Render, con despliegue continuo después del CI
- [x] Promos con compra mínima y promos que piden una suscripción

Fuera de alcance por ahora: promociones combinadas (por ejemplo, descuento más
cuotas) y descuentos solo en productos seleccionados.

## Uso de IA

Desarrollé este proyecto con Claude (Anthropic) como asistente: lo usé para
discutir alternativas de diseño y para escribir código y tests. En cada bifurcación
evalué las opciones y tomé la decisión; el porqué de cada una está explicado en
[Decisiones y por qué](#decisiones-y-por-qué).

## Licencia

[MIT](LICENSE)
