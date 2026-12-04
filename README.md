# Cuotify

[![CI](https://github.com/milicarrio/cuotify/actions/workflows/ci.yml/badge.svg)](https://github.com/milicarrio/cuotify/actions/workflows/ci.yml)

Comparador de beneficios de tarjetas y billeteras virtuales para Córdoba, Argentina.

Responde una pregunta concreta: **dada una compra en un comercio, ¿con cuál de mis
medios de pago me conviene pagar?**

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

El núcleo de dominio está terminado y testeado, con carga de beneficios desde CSV.
Todavía no tiene una interfaz para usarlo (API o línea de comandos): ver
[hoja de ruta](#hoja-de-ruta).

## Cómo correrlo

Requisito: Java 21 o superior. No hace falta instalar Maven: el proyecto trae el
Maven Wrapper, que descarga la versión correcta la primera vez.

```sh
./mvnw test        # Linux / macOS
.\mvnw.cmd test    # Windows
```

## Diseño

### Paquetes

```
com.cuotify
├── dominio/          modelo y reglas de negocio, sin frameworks
├── aplicacion/       casos de uso e interfaces de los repositorios
└── infraestructura/
    └── csv/          lectura de CSV y repositorios en memoria
```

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
marca cada lugar que no lo contempla. Eso pasa en dos lugares, el cálculo del ahorro
y el desempate del comparador.

**Todo se mide en una sola escala: pesos de hoy.** `CalculadoraDeAhorro` convierte
cualquier beneficio en su ahorro a valor presente. Supuesto: pagar de contado es
pagar hoy, y la primera cuota se paga a un mes. El cálculo vive en una clase aparte,
y no en cada beneficio, porque la tasa es un dato de la comparación y no del
beneficio: un descuento recibiría una tasa que no usa.

**Composición antes que herencia.** Comercio, medio de pago, días de la semana y
vigencia son comunes a los dos tipos de beneficio. Viven en el record `Condiciones`,
que cada beneficio compone. Los records no pueden heredar de una clase, y así las
reglas de aplicabilidad están escritas en un solo lugar.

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
definidas en `aplicacion`. Hoy las implementa la infraestructura con CSV cargados en
memoria; cuando llegue PostgreSQL, se agrega otra implementación y el caso de uso
no cambia. "Hoy" sale de un `Clock` inyectado, para que los tests fijen la fecha.

**La carga de CSV es todo o nada.** Si una línea tiene errores no se carga ninguna,
porque una promo salteada en silencio terminaría en una recomendación equivocada.
Se informan todos los errores juntos, cada uno con su número de línea, para
corregirlos de una vez. Las reglas de negocio no se repiten en el lector: las
validan los constructores del dominio, y el lector solo agrega el número de línea.

## Formato del CSV

```csv
tipo,comercio_id,medio_de_pago_id,porcentaje,tope,cuotas,dias,desde,hasta
DESCUENTO,carrefour,naranja-x,30,6000,,MIE|VIE,01/12/2026,31/12/2026
CUOTAS,carrefour,naranja-x,,,6,,01/12/2026,31/12/2026
```

- `tipo` es `DESCUENTO` o `CUOTAS`. Las columnas que no corresponden al tipo quedan vacías.
- `dias`: `LUN`, `MAR`, `MIE`, `JUE`, `VIE`, `SAB`, `DOM`, separados por `|`. Vacío significa todos los días.
- Fechas en `dd/mm/aaaa`, con dos dígitos para día y mes. La vigencia incluye las dos puntas.
- Decimales con punto. Se ignoran las líneas en blanco y las que empiezan con `#`.

Los comercios y los medios de pago tienen sus propios catálogos, con el mismo
estilo y ids que no se pueden repetir:

```csv
id,nombre,rubro
carrefour,Carrefour,Supermercado
```

```csv
id,nombre,tipo
naranja-x,Naranja X,TARJETA_CREDITO
```

`tipo` es `TARJETA_CREDITO`, `TARJETA_DEBITO` o `BILLETERA_VIRTUAL`.

Hay ejemplos completos en [`src/main/resources/`](src/main/resources/). Sus datos
son inventados: no son promociones reales.

## Hoja de ruta

- [ ] API REST con Spring Boot
- [ ] Persistencia en PostgreSQL, con Docker
- [ ] Integración continua con GitHub Actions

Fuera de alcance por ahora: promociones combinadas (por ejemplo, descuento más
cuotas) y montos mínimos de compra.

## Uso de IA

Desarrollé este proyecto con Claude (Anthropic) como asistente: lo usé para
discutir alternativas de diseño y para escribir código y tests. En cada bifurcación
evalué las opciones y tomé la decisión; el porqué de cada una está explicado en
[Decisiones y por qué](#decisiones-y-por-qué).

## Licencia

[MIT](LICENSE)
