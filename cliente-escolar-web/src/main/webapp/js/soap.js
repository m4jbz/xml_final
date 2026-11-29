// Cliente SOAP 1.1 mínimo para el navegador: lee el WSDL en tiempo de ejecución y arma los sobres.
// No existe una biblioteca SOAP madura para navegador, así que el enlace se resuelve con DOMParser y fetch.

const NS_WSDL = "http://schemas.xmlsoap.org/wsdl/";
const NS_SOAP_WSDL = "http://schemas.xmlsoap.org/wsdl/soap/";
const NS_SOBRE = "http://schemas.xmlsoap.org/soap/envelope/";

/** Último intercambio, para el inspector de mensajes. */
export const bitacora = { peticion: "", respuesta: "", url: "", estado: "" };
const oyentes = [];
export function alCambiarBitacora(fn) { oyentes.push(fn); }

/** El endpoint no respondió o respondió algo que no es SOAP (por ejemplo HTTP 404 tras un retiro). */
export class ErrorTransporte extends Error {}

export class ErrorSoap extends Error {
  constructor(faultcode, faultstring, codigo, detalle) {
    super(faultstring);
    this.faultcode = faultcode;
    this.codigo = codigo;
    this.detalle = detalle;
  }
}

export function escaparXml(texto) {
  return String(texto ?? "")
    .replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;").replaceAll("'", "&apos;");
}

function parsear(texto, origen) {
  const doc = new DOMParser().parseFromString(texto, "application/xml");
  if (doc.getElementsByTagName("parsererror").length > 0) {
    throw new Error(`La respuesta de ${origen} no es XML válido`);
  }
  return doc;
}

function hijos(elemento, ns, local) {
  return [...elemento.children].filter(e => e.localName === local && (ns === "*" || e.namespaceURI === ns));
}

/** Resuelve un QName escrito como "prefijo:local" usando los prefijos declarados en el nodo. */
function qname(nodo, valor) {
  const [prefijo, local] = valor.includes(":") ? valor.split(":") : [null, valor];
  return { ns: nodo.lookupNamespaceURI(prefijo), local };
}

/**
 * Descarga y analiza un WSDL 1.1 con binding SOAP. Devuelve el espacio de nombres destino,
 * la dirección física declarada en <service>, el soapAction de cada operación y el encabezado
 * que exige cada operación (si lo hay).
 */
export async function cargarWsdl(urlWsdl) {
  const r = await fetch(urlWsdl);
  if (!r.ok) throw new Error(`El WSDL ${urlWsdl} respondió HTTP ${r.status}`);
  const doc = parsear(await r.text(), urlWsdl);
  const def = doc.documentElement;
  if (def.localName !== "definitions" || def.namespaceURI !== NS_WSDL) {
    throw new Error(`${urlWsdl} no es un documento WSDL 1.1`);
  }

  const mensajes = new Map();
  for (const m of hijos(def, NS_WSDL, "message")) {
    const partes = new Map();
    for (const p of hijos(m, NS_WSDL, "part")) {
      if (p.getAttribute("element")) partes.set(p.getAttribute("name"), qname(p, p.getAttribute("element")));
    }
    mensajes.set(m.getAttribute("name"), partes);
  }

  const operaciones = new Map();
  for (const b of hijos(def, NS_WSDL, "binding")) {
    if (hijos(b, NS_SOAP_WSDL, "binding").length === 0) continue;
    for (const op of hijos(b, NS_WSDL, "operation")) {
      const soapOp = hijos(op, NS_SOAP_WSDL, "operation")[0];
      const entrada = hijos(op, NS_WSDL, "input")[0];
      const encabezados = entrada ? hijos(entrada, NS_SOAP_WSDL, "header").map(h => {
        const msg = qname(h, h.getAttribute("message")).local;
        return mensajes.get(msg)?.get(h.getAttribute("part"));
      }).filter(Boolean) : [];
      operaciones.set(op.getAttribute("name"), {
        soapAction: soapOp?.getAttribute("soapAction") ?? "",
        encabezados,
      });
    }
  }

  const direccion = doc.getElementsByTagNameNS(NS_SOAP_WSDL, "address")[0];
  if (!direccion) throw new Error(`El WSDL ${urlWsdl} no declara <soap:address>`);

  return {
    urlWsdl,
    nombre: def.getAttribute("name"),
    tns: def.getAttribute("targetNamespace"),
    endpoint: direccion.getAttribute("location"),
    operaciones,
  };
}

/**
 * Invoca una operación Document/Literal wrapped. "parametros" es un arreglo de pares [nombre, valor]
 * en el orden del esquema; "encabezado" es XML ya armado para <soap:Header> o null.
 * Devuelve el elemento envoltorio de la respuesta (por ejemplo <ns2:BuscarPorCategoriaResponse>).
 */
export async function invocar(servicio, operacion, parametros, encabezado = null) {
  const op = servicio.operaciones.get(operacion);
  if (!op) throw new Error(`El WSDL de ${servicio.nombre} no declara la operación ${operacion}`);

  const cuerpo = parametros.map(([n, v]) => `<${n}>${escaparXml(v)}</${n}>`).join("");
  const sobre =
    `<?xml version="1.0" encoding="UTF-8"?>` +
    `<soapenv:Envelope xmlns:soapenv="${NS_SOBRE}" xmlns:tns="${servicio.tns}">` +
    (encabezado ? `<soapenv:Header>${encabezado}</soapenv:Header>` : `<soapenv:Header/>`) +
    `<soapenv:Body><tns:${operacion}>${cuerpo}</tns:${operacion}></soapenv:Body>` +
    `</soapenv:Envelope>`;

  bitacora.url = servicio.endpoint;
  bitacora.peticion = sobre;
  bitacora.respuesta = "";
  bitacora.estado = "enviando";
  oyentes.forEach(fn => fn(bitacora));

  let r;
  try {
    r = await fetch(servicio.endpoint, {
      method: "POST",
      headers: { "Content-Type": "text/xml; charset=utf-8", "SOAPAction": `"${op.soapAction}"` },
      body: sobre,
    });
  } catch (e) {
    bitacora.estado = "sin conexión";
    oyentes.forEach(fn => fn(bitacora));
    throw new ErrorTransporte(`No hay conexión con ${servicio.endpoint}`);
  }
  const texto = await r.text();
  bitacora.respuesta = texto;
  bitacora.estado = `HTTP ${r.status}`;
  oyentes.forEach(fn => fn(bitacora));

  // SOAP 1.1 sobre HTTP solo usa 200 (respuesta) y 500 (Fault).
  if (r.status !== 200 && r.status !== 500) {
    throw new ErrorTransporte(`${servicio.endpoint} respondió HTTP ${r.status}`);
  }
  const doc = parsear(texto, servicio.endpoint);
  const body = doc.getElementsByTagNameNS(NS_SOBRE, "Body")[0];
  const fault = body && hijos(body, NS_SOBRE, "Fault")[0];
  if (fault) {
    const texto = local => fault.getElementsByTagNameNS("*", local)[0]?.textContent ?? "";
    throw new ErrorSoap(texto("faultcode"), texto("faultstring"), texto("codigo"),
      fault.getElementsByTagNameNS("*", "detail")[0]);
  }
  if (!body || !body.firstElementChild) throw new Error("Respuesta SOAP sin contenido en <Body>");
  return body.firstElementChild;
}

/** Texto del primer descendiente con ese nombre local, o null. */
export function valor(elemento, local) {
  const e = [...elemento.children].find(h => h.localName === local);
  if (!e) return null;
  if (e.getAttributeNS("http://www.w3.org/2001/XMLSchema-instance", "nil") === "true") return null;
  return e.textContent;
}

export function todos(elemento, local) {
  return [...elemento.children].filter(h => h.localName === local);
}
