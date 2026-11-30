import { cargarWsdl, invocar, ErrorSoap, ErrorTransporte, valor, todos, escaparXml, alCambiarBitacora } from "./soap.js";

const $ = id => document.getElementById(id);

let config;
let catalogo;   // WSDL del catálogo analizado
let gestion;    // WSDL del servicio de negocio, obtenido del catálogo
let version;
let token = sessionStorage.getItem("token");

// ---------------------------------------------------------------------------
// Descubrimiento dinámico: config.json solo contiene la dirección del catálogo.
// ---------------------------------------------------------------------------

async function descubrir() {
  gestion = null;
  pintarEnlace();
  catalogo = await cargarWsdl(config.catalogoWsdl);
  const resp = await invocar(catalogo, "BuscarPorCategoria", [["categoria", config.categoria]]);
  const servicios = todos(resp, "servicio");
  const elegido = servicios.find(s => valor(hijo(s, "paginasAmarillas"), "nombreServicio") === config.servicio)
    ?? servicios[0];
  if (!elegido) throw new Error(`El catálogo no tiene servicios en la categoría "${config.categoria}"`);
  const verde = todos(elegido, "paginaVerde").find(v => valor(v, "activo") === "true");
  if (!verde) throw new Error("El servicio no tiene un binding vigente en las páginas verdes");
  version = valor(verde, "version");
  gestion = await cargarWsdl(valor(verde, "urlWsdl"));
  pintarEnlace();
}

function hijo(elemento, local) {
  return [...elemento.children].find(h => h.localName === local);
}

function pintarEnlace() {
  $("enl-catalogo").textContent = config.catalogoWsdl;
  $("enl-categoria").textContent = config.categoria;
  $("enl-wsdl").textContent = gestion?.urlWsdl ?? "…";
  $("enl-endpoint").textContent = gestion?.endpoint ?? "…";
  $("enl-version").textContent = gestion ? version : "…";
}

/** Llama a ServicioGestionTecNM; si el endpoint dejó de responder, vuelve a consultar el catálogo una vez. */
async function llamarGestion(operacion, parametros) {
  if (!gestion) await descubrir();
  try {
    return await invocar(gestion, operacion, parametros, encabezado(operacion));
  } catch (e) {
    if (!(e instanceof ErrorTransporte)) throw e;
    await descubrir();
    return invocar(gestion, operacion, parametros, encabezado(operacion));
  }
}

/** El nombre y espacio de nombres del encabezado salen del <soap:header> del binding en el WSDL. */
function encabezado(operacion) {
  const qn = gestion.operaciones.get(operacion)?.encabezados[0];
  const modo = document.querySelector("input[name=modo]:checked").value;
  if (!qn || modo === "ausente") return null;
  const valorToken = modo === "invalido" ? "0".repeat(64) : (token ?? "");
  return `<h:${qn.local} xmlns:h="${qn.ns}"><TokenAcceso>${escaparXml(valorToken)}</TokenAcceso></h:${qn.local}>`;
}

// ---------------------------------------------------------------------------
// Presentación
// ---------------------------------------------------------------------------

function mostrar(id, html, tipo = "ok") {
  const el = $(id);
  el.hidden = false;
  el.className = `resultado ${tipo}`;
  el.innerHTML = html;
}

function mostrarError(id, e) {
  if (e instanceof ErrorSoap) {
    mostrar(id, `<strong>soap:Fault</strong> <code>${escaparXml(e.faultcode)}</code>` +
      (e.codigo ? ` · <code>${escaparXml(e.codigo)}</code>` : "") +
      `<p>${escaparXml(e.message)}</p>`, "error");
  } else {
    mostrar(id, `<strong>Error</strong><p>${escaparXml(e.message)}</p>`, "error");
  }
}

function pintarSesion(usuario, departamento, expira) {
  $("estado-sesion").textContent = token
    ? `${usuario ?? "sesión activa"}${departamento ? " · " + departamento : ""}${expira ? " · expira " + expira : ""}`
    : "Sin sesión";
}

function fecha(iso) {
  return iso ? new Date(iso).toLocaleString("es-MX") : "";
}

alCambiarBitacora(b => {
  $("insp-url").textContent = b.url;
  $("insp-estado").textContent = b.estado;
  $("insp-peticion").textContent = formatearXml(b.peticion);
  $("insp-respuesta").textContent = formatearXml(b.respuesta);
});

function formatearXml(xml) {
  if (!xml) return "";
  let nivel = 0;
  return xml.replace(/>\s*</g, ">\n<").split("\n").map(linea => {
    if (/^<\//.test(linea)) nivel = Math.max(nivel - 1, 0);
    const salida = "  ".repeat(nivel) + linea;
    if (/^<[^!?/][^>]*[^/]>$/.test(linea) && !/<\/[^>]+>$/.test(linea)) nivel++;
    return salida;
  }).join("\n");
}

// ---------------------------------------------------------------------------
// Operaciones
// ---------------------------------------------------------------------------

$("form-sesion").addEventListener("submit", async ev => {
  ev.preventDefault();
  const f = new FormData(ev.target);
  try {
    const r = await llamarGestion("AutenticarOperacion", [["usuario", f.get("usuario")], ["clave", f.get("clave")]]);
    const t = hijo(r, "TokenAcceso");
    token = valor(t, "token");
    sessionStorage.setItem("token", token);
    pintarSesion(valor(t, "usuario"), valor(t, "departamento"), fecha(valor(t, "expira")));
    mostrar("res-sesion", `Token emitido para <strong>${escaparXml(valor(t, "usuario"))}</strong> ` +
      `(${escaparXml(valor(t, "departamento"))}). Expira: ${escaparXml(fecha(valor(t, "expira")))}` +
      `<p><code class="token">${escaparXml(token)}</code></p>`);
  } catch (e) {
    mostrarError("res-sesion", e);
  }
});

function generarXml() {
  const f = new FormData($("form-alumno"));
  const campo = n => {
    const v = (f.get(n) ?? "").toString().trim();
    return v === "" && n === "ApellidoMaterno" ? null : `  <${n}>${escaparXml(v)}</${n}>`;
  };
  const campos = ["NumeroControl", "ApellidoPaterno", "ApellidoMaterno", "Nombre", "Domicilio", "Telefono",
    "Carrera", "Semestre"].map(campo).filter(Boolean);
  $("xml-alumno").value =
    `<?xml version="1.0" encoding="UTF-8"?>\n<Alumno xmlns="http://tecnm.mx/esquemas/alumno">\n` +
    campos.join("\n") + `\n</Alumno>`;
}

$("btn-generar").addEventListener("click", generarXml);

$("btn-registrar").addEventListener("click", async () => {
  if (!$("xml-alumno").value.trim()) generarXml();
  try {
    const r = hijo(await llamarGestion("RegistrarAlumnoYValidarXML", [["xmlAlumno", $("xml-alumno").value]]),
      "ResultadoRegistro");
    const errores = todos(r, "error").map(e => `<li>${escaparXml(e.textContent)}</li>`).join("");
    if (valor(r, "exito") === "true") {
      mostrar("res-registro", `${escaparXml(valor(r, "mensaje"))}` +
        `<p>Código de confirmación: <code>${escaparXml(valor(r, "codigoConfirmacion"))}</code></p>`);
    } else {
      mostrar("res-registro", `<strong>${escaparXml(valor(r, "mensaje"))}</strong>` +
        (errores ? `<ul>${errores}</ul>` : ""), "error");
    }
  } catch (e) {
    mostrarError("res-registro", e);
  }
});

$("form-historial").addEventListener("submit", async ev => {
  ev.preventDefault();
  const nc = new FormData(ev.target).get("numeroControl");
  try {
    const l = hijo(await llamarGestion("ConsultarHistorialAcademico", [["numeroControl", nc]]), "ListaMaterias");
    const filas = todos(l, "materia").map(m => {
      const estado = valor(m, "estado");
      return `<tr><td><code>${escaparXml(valor(m, "clave"))}</code></td><td>${escaparXml(valor(m, "nombre"))}</td>` +
        `<td class="num">${escaparXml(valor(m, "creditos"))}</td><td>${escaparXml(valor(m, "periodo"))}</td>` +
        `<td class="num">${escaparXml(valor(m, "calificacion"))}</td>` +
        `<td><span class="etiqueta ${estado === "Acreditado" ? "si" : "no"}">${escaparXml(estado)}</span></td></tr>`;
    }).join("");
    mostrar("res-historial",
      `<div class="ficha"><strong>${escaparXml(valor(l, "nombreAlumno"))}</strong> · ` +
      `${escaparXml(valor(l, "numeroControl"))} · ${escaparXml(valor(l, "carrera"))} · ` +
      `semestre ${escaparXml(valor(l, "semestre"))}<br>Promedio: <strong>${escaparXml(valor(l, "promedio") ?? "sin calificaciones")}</strong>` +
      ` · Acreditadas: ${escaparXml(valor(l, "materiasAcreditadas"))}` +
      ` · No acreditadas: ${escaparXml(valor(l, "materiasNoAcreditadas"))}</div>` +
      (filas ? `<table><thead><tr><th>Clave</th><th>Asignatura</th><th>Créditos</th><th>Periodo</th>` +
        `<th>Calificación</th><th>Estado</th></tr></thead><tbody>${filas}</tbody></table>`
        : `<p>El alumno no tiene materias registradas.</p>`));
  } catch (e) {
    mostrarError("res-historial", e);
  }
});

// ---------------------------------------------------------------------------
// Catálogo UDDI
// ---------------------------------------------------------------------------

function tarjetaServicio(s) {
  const b = hijo(s, "paginasBlancas");
  const a = hijo(s, "paginasAmarillas");
  const verdes = todos(s, "paginaVerde").map(v =>
    `<tr><td>${escaparXml(valor(v, "version"))}</td><td><code>${escaparXml(valor(v, "urlWsdl"))}</code></td>` +
    `<td>${valor(v, "activo") === "true" ? '<span class="etiqueta si">vigente</span>' : ""}</td>` +
    `<td>${escaparXml(fecha(valor(v, "fechaRegistro")))}</td></tr>`).join("");
  return `<article class="tarjeta">
    <h3>${escaparXml(valor(a, "nombreServicio"))}</h3>
    <div class="paginas">
      <div class="blancas"><h4>Páginas blancas</h4>
        <p><strong>${escaparXml(valor(b, "departamento"))}</strong></p>
        <p>${escaparXml(valor(b, "contactoNombre"))} · ${escaparXml(valor(b, "contactoCorreo"))} · ${escaparXml(valor(b, "contactoTelefono"))}</p>
        <p>${escaparXml(valor(b, "descripcion"))}</p>
        <p class="clave">${escaparXml(valor(b, "entityKey"))}</p></div>
      <div class="amarillas"><h4>Páginas amarillas</h4>
        <p>${todos(a, "categoria").map(c => `<span class="etiqueta">${escaparXml(c.textContent)}</span>`).join(" ")}</p>
        <p>${escaparXml(valor(a, "descripcion"))}</p>
        <p class="clave">${escaparXml(valor(a, "serviceKey"))}</p></div>
      <div class="verdes"><h4>Páginas verdes</h4>
        <table><thead><tr><th>Versión</th><th>WSDL</th><th></th><th>Registro</th></tr></thead><tbody>${verdes}</tbody></table></div>
    </div>
  </article>`;
}

async function cargarCategorias() {
  const r = await invocar(catalogo, "ListarCategorias", []);
  $("sel-categoria").innerHTML = todos(r, "categoria")
    .map(c => `<option${c.textContent === config.categoria ? " selected" : ""}>${escaparXml(c.textContent)}</option>`)
    .join("");
}

$("form-busqueda").addEventListener("submit", async ev => {
  ev.preventDefault();
  try {
    const r = await invocar(catalogo, "BuscarPorCategoria", [["categoria", new FormData(ev.target).get("categoria")]]);
    const nombres = todos(r, "servicio").map(s => valor(hijo(s, "paginasAmarillas"), "nombreServicio"));
    // La búsqueda solo trae el binding vigente; el detalle trae todas las versiones registradas.
    const detalles = await Promise.all(nombres.map(n =>
      invocar(catalogo, "ObtenerDetalleServicio", [["nombreServicio", n]]).then(d => hijo(d, "servicio"))));
    $("res-catalogo").innerHTML = detalles.map(tarjetaServicio).join("") || "<p>Sin resultados.</p>";
  } catch (e) {
    $("res-catalogo").innerHTML = `<div class="resultado error">${escaparXml(e.message)}</div>`;
  }
});

$("form-endpoint").addEventListener("submit", async ev => {
  ev.preventDefault();
  const f = new FormData(ev.target);
  try {
    const r = await invocar(catalogo, "ActualizarEndpoint",
      [["nombreServicio", f.get("nombreServicio")], ["urlWsdl", f.get("urlWsdl")], ["version", f.get("version")]]);
    mostrar("res-endpoint", `Binding vigente actualizado.` + tarjetaServicio(hijo(r, "servicio")));
  } catch (e) {
    mostrarError("res-endpoint", e);
  }
});

$("btn-redescubrir").addEventListener("click", async () => {
  try {
    await descubrir();
  } catch (e) {
    $("enl-wsdl").textContent = "Error: " + e.message;
  }
});

// ---------------------------------------------------------------------------
// Pestañas e inicio
// ---------------------------------------------------------------------------

document.querySelectorAll("[role=tab]").forEach(t => t.addEventListener("click", () => {
  document.querySelectorAll("[role=tab]").forEach(o => o.setAttribute("aria-selected", String(o === t)));
  document.querySelectorAll("[role=tabpanel]").forEach(p => { p.hidden = p.id !== t.dataset.panel; });
}));

(async () => {
  config = await (await fetch("config.json", { cache: "no-store" })).json();
  // Una ruta relativa se resuelve contra el host desde el que se abrió la página, sea cual sea su IP.
  config.catalogoWsdl = new URL(config.catalogoWsdl, location.href).href;
  pintarSesion();
  try {
    await descubrir();
    await cargarCategorias();
  } catch (e) {
    $("enl-wsdl").textContent = "Error: " + e.message;
  }
})();
