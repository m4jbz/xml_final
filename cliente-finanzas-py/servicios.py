"""Descubrimiento en el catálogo UDDI y consumo de ServicioGestionTecNM con zeep.

El único dato fijo es la URL del catálogo (config.json o la variable TECNM_CATALOGO_WSDL).
La URL del servicio de negocio se obtiene de las páginas verdes en tiempo de ejecución y zeep
construye el proxy a partir del WSDL que recibe, incluida la dirección de <soap:address>.
"""

import json
import os
import sys
from dataclasses import dataclass
from pathlib import Path

import requests
from lxml import etree
from zeep import Client, Settings
from zeep.exceptions import Fault, TransportError
from zeep.plugins import HistoryPlugin
from zeep.transports import Transport

RAIZ = Path(__file__).resolve().parent


def _ruta_config():
    # Empaquetado con PyInstaller, __file__ apunta a la carpeta temporal de extracción. Un config.json
    # junto al .exe tiene prioridad, para poder cambiar la URL del catálogo sin recompilar.
    if getattr(sys, "frozen", False):
        externo = Path(sys.executable).resolve().parent / "config.json"
        if externo.is_file():
            return externo
    return RAIZ / "config.json"


def cargar_config():
    with open(_ruta_config(), encoding="utf-8") as f:
        config = json.load(f)
    config["catalogoWsdl"] = os.environ.get("TECNM_CATALOGO_WSDL", config["catalogoWsdl"])
    return config


@dataclass
class Enlace:
    url_wsdl: str
    endpoint: str
    version: str
    departamento: str


class ErrorServicio(Exception):
    """soap:Fault devuelto por el servidor, con el código de negocio del <detail> si existe."""

    def __init__(self, fault: Fault):
        self.faultcode = fault.code
        self.codigo = None
        if fault.detail is not None:
            codigo = fault.detail.find(".//codigo")
            self.codigo = codigo.text if codigo is not None else None
        super().__init__(fault.message)


def _xml(elemento):
    if elemento is None:
        return ""
    return etree.tostring(elemento, pretty_print=True, encoding="unicode")


class ClienteFinanzas:
    def __init__(self, config):
        self.config = config
        self.historial = HistoryPlugin(maxlen=1)
        self.transporte = Transport(timeout=10, operation_timeout=15)
        self.ajustes = Settings(strict=True, xml_huge_tree=False)
        self.catalogo = None
        self.gestion = None
        self.enlace = None
        self.token = None
        self.modo_encabezado = "valido"

    def _cliente(self, url_wsdl):
        return Client(url_wsdl, transport=self.transporte, settings=self.ajustes, plugins=[self.historial])

    def ultimo_intercambio(self):
        """Petición y respuesta SOAP más recientes, tal como viajaron."""
        try:
            return _xml(self.historial.last_sent["envelope"]), _xml(self.historial.last_received["envelope"])
        except (IndexError, TypeError):
            return "", ""

    # ------------------------------------------------------------------
    # Descubrimiento
    # ------------------------------------------------------------------

    def descubrir(self):
        self.gestion = None
        self.enlace = None
        self.catalogo = self._cliente(self.config["catalogoWsdl"])
        try:
            servicios = self.catalogo.service.BuscarPorCategoria(categoria=self.config["categoria"])
        except Fault as f:
            raise ErrorServicio(f) from None
        if not servicios:
            raise RuntimeError(f"El catálogo no tiene servicios en la categoría \"{self.config['categoria']}\"")
        elegido = next((s for s in servicios if s.paginasAmarillas.nombreServicio == self.config["servicio"]),
                       servicios[0])
        verde = next((v for v in elegido.paginaVerde if v.activo), None)
        if verde is None:
            raise RuntimeError("El servicio no tiene un binding vigente en las páginas verdes")

        self.gestion = self._cliente(verde.urlWsdl)
        self.enlace = Enlace(
            url_wsdl=verde.urlWsdl,
            endpoint=self.gestion.service._binding_options["address"],
            version=verde.version,
            departamento=elegido.paginasBlancas.departamento,
        )
        return self.enlace

    # ------------------------------------------------------------------
    # Operaciones
    # ------------------------------------------------------------------

    def _encabezado(self):
        if self.modo_encabezado == "ausente":
            return None
        token = "0" * 64 if self.modo_encabezado == "invalido" else (self.token or "")
        return {"Credenciales": {"TokenAcceso": token}}

    def _invocar(self, operacion, con_encabezado=True, **parametros):
        """Si el endpoint deja de responder, consulta de nuevo el catálogo y reintenta una vez."""
        for intento in (1, 2):
            if self.gestion is None:
                self.descubrir()
            argumentos = dict(parametros)
            encabezado = self._encabezado() if con_encabezado else None
            if encabezado:
                argumentos["_soapheaders"] = encabezado
            try:
                return getattr(self.gestion.service, operacion)(**argumentos)
            except Fault as f:
                raise ErrorServicio(f) from None
            except (requests.exceptions.ConnectionError, TransportError):
                if intento == 2:
                    raise
                self.gestion = None

    def autenticar(self, usuario, clave):
        t = self._invocar("AutenticarOperacion", con_encabezado=False, usuario=usuario, clave=clave)
        self.token = t.token
        return t

    def reinscripcion(self, numero_control, materias, beca):
        return self._invocar("ProcesarCalculoReinscripcion", numeroControl=numero_control,
                             materiasSeleccionadas=materias, porcentajeBeca=beca)
