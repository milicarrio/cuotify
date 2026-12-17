// Página de prueba de la API de Cuotify. No tiene lógica de negocio: pide los
// catálogos para armar el formulario, manda la consulta y muestra lo que vuelve.
//
// Los datos de la API se ponen con textContent y nunca con innerHTML: si un
// nombre trajera HTML, se mostraría como texto y no se ejecutaría (evita XSS).

const MEDIOS_GUARDADOS = "cuotify.medios";
const SUSCRIPCIONES_GUARDADAS = "cuotify.suscripciones";

const pesos = new Intl.NumberFormat("es-AR", { style: "currency", currency: "ARS" });

const NOMBRE_RED = { VISA: "Visa", MASTERCARD: "Mastercard", AMERICAN_EXPRESS: "American Express", CABAL: "Cabal" };
const NOMBRE_TIPO = {
    TARJETA_CREDITO: "tarjetas de crédito",
    TARJETA_DEBITO: "tarjetas de débito",
    BILLETERA_VIRTUAL: "billeteras virtuales",
};

const $ = (id) => document.getElementById(id);

/** Crea un elemento con texto. */
function elemento(etiqueta, texto, clase) {
    const e = document.createElement(etiqueta);
    if (texto !== undefined) e.textContent = texto;
    if (clase) e.className = clase;
    return e;
}

async function pedir(url) {
    const respuesta = await fetch(url);
    if (!respuesta.ok) throw new Error(`${url} respondió ${respuesta.status}`);
    return respuesta.json();
}

// --- Formulario --------------------------------------------------------------

let nombreDeEmisor = {};
let nombreDeSuscripcion = {};

async function cargarCatalogos() {
    const [comercios, medios, emisores, suscripciones] = await Promise.all([
        pedir("/api/comercios"), pedir("/api/medios-de-pago"), pedir("/api/emisores"),
        pedir("/api/suscripciones")]);

    nombreDeEmisor = Object.fromEntries(emisores.map((e) => [e.id, e.nombre]));
    nombreDeSuscripcion = Object.fromEntries(suscripciones.map((s) => [s.id, s.nombre]));

    for (const comercio of comercios) {
        const opcion = elemento("option", comercio.nombre);
        opcion.value = comercio.id;
        $("comercio").append(opcion);
    }

    // Casillas agrupadas por emisor, con los medios que se tildaron la última vez.
    const guardados = new Set(JSON.parse(localStorage.getItem(MEDIOS_GUARDADOS) ?? "[]"));
    for (const emisor of emisores) {
        const delEmisor = medios.filter((m) => m.emisorId === emisor.id);
        if (delEmisor.length === 0) continue;
        $("medios").append(elemento("div", emisor.nombre, "grupo"));
        for (const medio of delEmisor) {
            $("medios").append(casilla(medio, guardados.size === 0 || guardados.has(medio.id)));
        }
    }

    // Las suscripciones arrancan sin tildar: se pagan aparte, y suponer que alguien
    // tiene una mostraría ahorros que no va a tener.
    const suscripcionesGuardadas = new Set(JSON.parse(localStorage.getItem(SUSCRIPCIONES_GUARDADAS) ?? "[]"));
    for (const suscripcion of suscripciones) {
        $("suscripciones").append(casilla(suscripcion, suscripcionesGuardadas.has(suscripcion.id)));
    }
    $("grupo-suscripciones").hidden = suscripciones.length === 0;

    // Hoy, en la fecha local del navegador.
    const hoy = new Date();
    hoy.setMinutes(hoy.getMinutes() - hoy.getTimezoneOffset());
    $("fecha").value = hoy.toISOString().slice(0, 10);

    $("comparar").disabled = false;
}

/** Una casilla con su etiqueta, para algo del catálogo que tiene id y nombre. */
function casilla({ id, nombre }, tildada) {
    const entrada = elemento("input");
    entrada.type = "checkbox";
    entrada.value = id;
    entrada.checked = tildada;
    const etiqueta = elemento("label");
    etiqueta.append(entrada, " " + nombre);
    return etiqueta;
}

/** Mensaje mientras se espera a la API; sin texto, se oculta. */
function estado(texto) {
    $("estado").textContent = texto ?? "";
    $("estado").hidden = !texto;
}

// --- Consulta y resultado -----------------------------------------------------

async function comparar(evento) {
    evento.preventDefault();
    const medios = [...document.querySelectorAll("#medios input:checked")].map((c) => c.value);
    localStorage.setItem(MEDIOS_GUARDADOS, JSON.stringify(medios));
    const suscripciones = [...document.querySelectorAll("#suscripciones input:checked")].map((c) => c.value);
    localStorage.setItem(SUSCRIPCIONES_GUARDADAS, JSON.stringify(suscripciones));

    const parametros = new URLSearchParams({
        comercio: $("comercio").value,
        monto: $("monto").value,
        fecha: $("fecha").value,
    });
    // Sin medios tildados no se manda el parámetro: la API responde el 400, y se muestra.
    for (const medio of medios) parametros.append("medios", medio);
    for (const suscripcion of suscripciones) parametros.append("suscripciones", suscripcion);
    if ($("tasa").value) parametros.set("tasa", $("tasa").value);

    $("comparar").disabled = true;
    estado("Consultando la API…");
    let respuesta, cuerpo;
    try {
        respuesta = await fetch("/api/comparaciones?" + parametros);
        cuerpo = await respuesta.json();
    } catch (e) {
        // Sin conexión, o una respuesta que no es JSON.
        mostrarErrores([`No se pudo consultar la API (${e.message})`]);
        return;
    } finally {
        estado();
        $("comparar").disabled = false;
    }
    if (respuesta.ok) {
        mostrarResultados(cuerpo);
    } else {
        // ProblemDetail: "errores" si la API los lista, si no "detail".
        mostrarErrores(cuerpo.errores ?? [cuerpo.detail ?? `error ${respuesta.status}`]);
    }
}

function mostrarErrores(errores) {
    $("resultados").replaceChildren();
    $("errores").replaceChildren(elemento("strong", "No se pudo comparar:"),
        ...errores.map((e) => elemento("div", e)));
    $("errores").hidden = false;
}

function mostrarResultados(comparacion) {
    $("errores").hidden = true;
    $("resultados").replaceChildren(...comparacion.resultados.map((r) => {
        const item = elemento("li");
        item.append(
            elemento("div", r.medioDePago.nombre),
            elemento("div", `Ahorrás ${pesos.format(r.ahorro)}`, "ahorro"),
            elemento("div", `Te cuesta ${pesos.format(r.costoEnPesosDeHoy)} en pesos de hoy`, "detalle"),
            elemento("div", describir(r.beneficio), "detalle"));
        if (r.beneficio?.relevamiento) item.append(describirRelevamiento(r.beneficio.relevamiento));
        return item;
    }));
}

/** "Fuente: ... · relevado el 28/11/2026". La API omite los datos que no conoce. */
function describirRelevamiento({ fuente, fecha }) {
    const linea = elemento("div", undefined, "detalle relevamiento");
    if (fuente) linea.append("Fuente: ", enlaceSiEsWeb(fuente));
    if (fuente && fecha) linea.append(" · ");
    if (fecha) linea.append(`relevado el ${fecha.split("-").reverse().join("/")}`);
    return linea;
}

/**
 * Un link solo si la fuente es una dirección web. Un href con otro esquema, como
 * "javascript:...", ejecutaría código al hacer clic: por eso se mira el protocolo
 * ya interpretado por URL, y no si el texto "empieza con http".
 */
function enlaceSiEsWeb(fuente) {
    let url;
    try {
        url = new URL(fuente);
    } catch {
        return fuente;  // texto libre, como "folleto del súper"
    }
    if (url.protocol !== "http:" && url.protocol !== "https:") return fuente;
    const enlace = elemento("a", fuente);
    enlace.href = url.href;
    enlace.rel = "noopener noreferrer";
    enlace.target = "_blank";
    return enlace;
}

function describir(beneficio) {
    if (beneficio === null) return "Sin beneficio vigente";
    const que = beneficio.tipo === "DESCUENTO"
        ? `${beneficio.porcentaje}% de descuento` + (beneficio.tope === null ? "" : `, tope ${pesos.format(beneficio.tope)}`)
        : `${beneficio.cuotas} cuotas sin interés`;
    const minimo = beneficio.montoMinimo === null ? "" : `, compra mínima ${pesos.format(beneficio.montoMinimo)}`;
    const suscripcion = beneficio.suscripcionRequerida === null ? ""
        : `, con ${nombreDeSuscripcion[beneficio.suscripcionRequerida] ?? beneficio.suscripcionRequerida}`;
    return `${que}${minimo}${suscripcion} · ${describirAlcance(beneficio.alcance)}`;
}

/** {"emisorId":"galicia"} → "promo para todos los medios de pago de Banco Galicia". */
function describirAlcance(alcance) {
    if (alcance.medioDePagoId) return "promo de este medio de pago";
    let quienes = alcance.tipoMedio ? NOMBRE_TIPO[alcance.tipoMedio]
        : alcance.red ? "tarjetas" : "todos los medios de pago";
    if (alcance.red) quienes += " " + NOMBRE_RED[alcance.red];
    if (alcance.emisorId) quienes += " de " + (nombreDeEmisor[alcance.emisorId] ?? alcance.emisorId);
    return "promo para " + quienes;
}

$("formulario").addEventListener("submit", comparar);
cargarCatalogos()
    .catch((e) => mostrarErrores([e.message]))
    .finally(() => estado());
