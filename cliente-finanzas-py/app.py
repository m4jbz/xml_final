"""Cliente de escritorio del departamento de Finanzas: genera comprobantes de reinscripción."""

import sys
import tkinter as tk
from tkinter import messagebox, ttk

import requests

from servicios import ClienteFinanzas, ErrorServicio, cargar_config

COLOR_ESTATUS = {"Autorizado": "#1f6f43", "No autorizado": "#9b1c1c", "En Proceso": "#a86300"}
MONO = ("Consolas", 9) if sys.platform == "win32" else ("DejaVu Sans Mono", 9)


def moneda(valor):
    return f"${valor:,.2f}"


class Aplicacion(tk.Tk):
    def __init__(self, cliente: ClienteFinanzas):
        super().__init__()
        self.cliente = cliente
        self.title("Finanzas · Comprobantes de reinscripción · TecNM")
        self.geometry("1280x940")
        self.minsize(1100, 860)
        estilo = ttk.Style(self)
        if "clam" in estilo.theme_names():
            estilo.theme_use("clam")
        estilo.configure("Titulo.TLabel", font=("TkDefaultFont", 13, "bold"))
        estilo.configure("Dato.TLabel", font=MONO)
        estilo.configure("Etiqueta.TLabel", foreground="#5b6474")

        self._construir_enlace()
        # La barra de estado se empaqueta antes que el divisor para que este, que se expande,
        # no le quite su altura.
        self.estado = tk.StringVar(value="Listo")
        ttk.Label(self, textvariable=self.estado, relief="sunken", padding=(8, 3)).pack(fill="x", side="bottom")
        # tk.PanedWindow y no ttk.PanedWindow porque solo el primero admite altura mínima por panel.
        divisor = tk.PanedWindow(self, orient="vertical", sashwidth=8, sashrelief="raised", borderwidth=0,
                                 background=estilo.lookup("TFrame", "background"))
        divisor.pack(fill="both", expand=True)
        cuerpo = ttk.Frame(divisor, padding=(10, 0, 10, 0))
        divisor.add(cuerpo, minsize=280, stretch="always")
        divisor.add(self._construir_inspector(divisor), minsize=120, stretch="never", padx=10, pady=4)
        cuerpo.columnconfigure(1, weight=1)
        cuerpo.rowconfigure(0, weight=1)
        izquierda = ttk.Frame(cuerpo)
        izquierda.grid(row=0, column=0, sticky="nsw", padx=(0, 10))
        self._construir_sesion(izquierda)
        self._construir_formulario(izquierda)
        self._construir_comprobante(cuerpo)

        self.after(100, self.redescubrir)

    # ------------------------------------------------------------------
    # Construcción de la interfaz
    # ------------------------------------------------------------------

    def _construir_enlace(self):
        marco = ttk.LabelFrame(self, text="Descubrimiento dinámico (catálogo UDDI)", padding=8)
        marco.pack(fill="x", padx=10, pady=10)
        marco.columnconfigure(1, weight=1)
        self.enlace = {}
        filas = [("catalogo", "Catálogo UDDI"), ("categoria", "Categoría buscada"), ("wsdl", "WSDL vigente"),
                 ("endpoint", "Endpoint (soap:address)"), ("version", "Versión / proveedor")]
        for i, (clave, texto) in enumerate(filas):
            ttk.Label(marco, text=texto, style="Etiqueta.TLabel").grid(row=i, column=0, sticky="w", padx=(0, 12))
            self.enlace[clave] = tk.StringVar(value="…")
            ttk.Label(marco, textvariable=self.enlace[clave], style="Dato.TLabel").grid(row=i, column=1, sticky="w")
        ttk.Button(marco, text="Redescubrir", command=self.redescubrir).grid(row=0, column=2, rowspan=2, sticky="ne")

    def _construir_sesion(self, padre):
        marco = ttk.LabelFrame(padre, text="Sesión (AutenticarOperacion)", padding=8)
        marco.pack(fill="x")
        self.usuario = tk.StringVar(value="finanzas")
        self.clave = tk.StringVar()
        ttk.Label(marco, text="Usuario").grid(row=0, column=0, sticky="w")
        ttk.Entry(marco, textvariable=self.usuario, width=22).grid(row=0, column=1, sticky="ew", pady=2)
        ttk.Label(marco, text="Clave").grid(row=1, column=0, sticky="w")
        entrada_clave = ttk.Entry(marco, textvariable=self.clave, show="•", width=22)
        entrada_clave.grid(row=1, column=1, sticky="ew", pady=2)
        entrada_clave.bind("<Return>", lambda _e: self.autenticar())
        ttk.Button(marco, text="Obtener token", command=self.autenticar).grid(row=2, column=1, sticky="e", pady=(4, 6))
        self.sesion = tk.StringVar(value="Sin sesión")
        ttk.Label(marco, textvariable=self.sesion, wraplength=280).grid(row=3, column=0, columnspan=2, sticky="w")

        ttk.Label(marco, text="Encabezado SOAP enviado:", style="Etiqueta.TLabel").grid(
            row=4, column=0, columnspan=2, sticky="w", pady=(8, 0))
        self.modo = tk.StringVar(value="valido")
        for i, (valor, texto) in enumerate([("valido", "Token obtenido"), ("ausente", "Sin encabezado"),
                                            ("invalido", "Token alterado")]):
            ttk.Radiobutton(marco, text=texto, value=valor, variable=self.modo,
                            command=lambda: setattr(self.cliente, "modo_encabezado", self.modo.get())).grid(
                row=5 + i, column=0, columnspan=2, sticky="w")

    def _construir_formulario(self, padre):
        marco = ttk.LabelFrame(padre, text="Reinscripción (ProcesarCalculoReinscripcion)", padding=8)
        marco.pack(fill="x", pady=10)
        self.numero_control = tk.StringVar(value="22670101")
        self.materias = tk.StringVar(value="7")
        self.beca = tk.StringVar(value="0")
        ttk.Label(marco, text="Número de control").grid(row=0, column=0, sticky="w")
        ttk.Entry(marco, textvariable=self.numero_control, width=14).grid(row=0, column=1, sticky="w", pady=2)
        ttk.Label(marco, text="Materias seleccionadas").grid(row=1, column=0, sticky="w")
        ttk.Spinbox(marco, textvariable=self.materias, from_=0, to=12, width=6).grid(row=1, column=1, sticky="w", pady=2)
        ttk.Label(marco, text="Porcentaje de beca").grid(row=2, column=0, sticky="w")
        ttk.Spinbox(marco, textvariable=self.beca, from_=0, to=100, increment=5, width=6).grid(
            row=2, column=1, sticky="w", pady=2)
        ttk.Label(marco, text="Cuota $2,000 (7 materias incluidas), $400 por materia extra, de 1 a 9 materias.",
                  style="Etiqueta.TLabel", wraplength=280).grid(row=3, column=0, columnspan=2, sticky="w", pady=4)
        ttk.Button(marco, text="Generar comprobante", command=self.generar).grid(row=4, column=1, sticky="e")

    def _construir_emitidos(self, padre, fila):
        marco = ttk.LabelFrame(padre, text="Comprobantes emitidos en esta sesión", padding=8)
        marco.grid(row=fila, column=0, columnspan=2, sticky="nsew", pady=(16, 0))
        padre.rowconfigure(fila, weight=1)
        columnas = ("folio", "alumno", "total", "estatus")
        self.emitidos = ttk.Treeview(marco, columns=columnas, show="headings", height=4)
        for c, ancho in zip(columnas, (140, 100, 110, 120)):
            self.emitidos.heading(c, text=c.capitalize())
            self.emitidos.column(c, width=ancho, anchor="e" if c == "total" else "w")
        self.emitidos.pack(fill="both", expand=True)
        self.comprobantes = {}
        self.emitidos.bind("<<TreeviewSelect>>", self._seleccionar_emitido)

    def _construir_comprobante(self, padre):
        marco = ttk.LabelFrame(padre, text="Comprobante de pago", padding=12)
        marco.grid(row=0, column=1, sticky="nsew")
        marco.columnconfigure(1, weight=1)
        self.campos = {}
        datos = [("folio", "Folio"), ("alumno", "Alumno"), ("emision", "Fecha de emisión"),
                 ("limite", "Fecha límite de pago"), ("solicitud", "Solicitud"), ("promedio", "Promedio")]
        for i, (clave, texto) in enumerate(datos):
            ttk.Label(marco, text=texto, style="Etiqueta.TLabel").grid(row=i, column=0, sticky="w", padx=(0, 16), pady=1)
            self.campos[clave] = tk.StringVar(value="")
            ttk.Label(marco, textvariable=self.campos[clave]).grid(row=i, column=1, sticky="w")

        ttk.Label(marco, text="Desglose de costos", style="Titulo.TLabel").grid(
            row=len(datos), column=0, columnspan=2, sticky="w", pady=(12, 4))
        self.desglose = ttk.Treeview(marco, columns=("concepto", "importe"), show="headings", height=6)
        self.desglose.heading("concepto", text="Concepto")
        self.desglose.heading("importe", text="Importe")
        self.desglose.column("concepto", width=360)
        self.desglose.column("importe", width=140, anchor="e")
        self.desglose.grid(row=len(datos) + 1, column=0, columnspan=2, sticky="ew")

        self.estatus = tk.Label(marco, text="", font=("TkDefaultFont", 14, "bold"), anchor="w")
        self.estatus.grid(row=len(datos) + 2, column=0, columnspan=2, sticky="w", pady=(12, 2))
        self.motivo = tk.StringVar(value="")
        ttk.Label(marco, textvariable=self.motivo, wraplength=620).grid(
            row=len(datos) + 3, column=0, columnspan=2, sticky="w")
        self._construir_emitidos(marco, len(datos) + 4)

    def _construir_inspector(self, padre):
        marco = ttk.LabelFrame(padre, text="Último intercambio SOAP (zeep HistoryPlugin)", padding=6)
        pestañas = ttk.Notebook(marco)
        pestañas.pack(fill="both", expand=True)
        self.inspector = {}
        for clave, texto in (("peticion", "Petición"), ("respuesta", "Respuesta")):
            contenedor = ttk.Frame(pestañas)
            contenedor.rowconfigure(0, weight=1)
            contenedor.columnconfigure(0, weight=1)
            caja = tk.Text(contenedor, height=9, font=MONO, wrap="none", background="#111620",
                           foreground="#cfe3ff", selectbackground="#3a5a80", selectforeground="#ffffff",
                           inactiveselectbackground="#3a5a80", state="disabled")
            vertical = ttk.Scrollbar(contenedor, orient="vertical", command=caja.yview)
            horizontal = ttk.Scrollbar(contenedor, orient="horizontal", command=caja.xview)
            caja.configure(yscrollcommand=vertical.set, xscrollcommand=horizontal.set)
            caja.grid(row=0, column=0, sticky="nsew")
            vertical.grid(row=0, column=1, sticky="ns")
            horizontal.grid(row=1, column=0, sticky="ew")
            # Deshabilitada, la caja no toma el foco al hacer clic y Ctrl+C no llegaría a ella.
            caja.bind("<Button-1>", lambda e: e.widget.focus_set())
            # En Tk sobre X11, Ctrl+A mueve el cursor al inicio de la línea en lugar de seleccionar todo.
            caja.bind("<Control-a>", self._seleccionar_todo)
            caja.bind("<Control-A>", self._seleccionar_todo)
            pestañas.add(contenedor, text=texto)
            self.inspector[clave] = caja
        return marco

    @staticmethod
    def _seleccionar_todo(evento):
        evento.widget.tag_add("sel", "1.0", "end-1c")
        return "break"

    # ------------------------------------------------------------------
    # Acciones
    # ------------------------------------------------------------------

    def _ejecutar(self, descripcion, funcion):
        self.estado.set(descripcion + "…")
        self.configure(cursor="watch")
        self.update_idletasks()
        try:
            resultado = funcion()
            self.estado.set(descripcion + ": correcto")
            return resultado
        except ErrorServicio as e:
            texto = f"soap:Fault {e.faultcode}" + (f" · {e.codigo}" if e.codigo else "") + f"\n\n{e}"
            self.estado.set(f"{descripcion}: soap:Fault {e.codigo or e.faultcode}")
            messagebox.showerror(descripcion, texto, parent=self)
        except requests.exceptions.RequestException as e:
            self.estado.set(f"{descripcion}: sin conexión")
            messagebox.showerror(descripcion, f"No hay conexión con el servidor.\n\n{e}", parent=self)
        except Exception as e:
            self.estado.set(f"{descripcion}: error")
            messagebox.showerror(descripcion, str(e), parent=self)
        finally:
            self.configure(cursor="")
            self._actualizar_inspector()
            self._pintar_enlace()
        return None

    def _actualizar_inspector(self):
        peticion, respuesta = self.cliente.ultimo_intercambio()
        for clave, texto in (("peticion", peticion), ("respuesta", respuesta)):
            caja = self.inspector[clave]
            caja.configure(state="normal")
            caja.delete("1.0", "end")
            caja.insert("1.0", texto)
            caja.configure(state="disabled")

    def _pintar_enlace(self):
        e = self.cliente.enlace
        self.enlace["catalogo"].set(self.cliente.config["catalogoWsdl"])
        self.enlace["categoria"].set(self.cliente.config["categoria"])
        self.enlace["wsdl"].set(e.url_wsdl if e else "…")
        self.enlace["endpoint"].set(e.endpoint if e else "…")
        self.enlace["version"].set(f"{e.version} · {e.departamento}" if e else "…")

    def redescubrir(self):
        self._ejecutar("Consulta al catálogo UDDI", self.cliente.descubrir)

    def autenticar(self):
        t = self._ejecutar("AutenticarOperacion", lambda: self.cliente.autenticar(self.usuario.get(), self.clave.get()))
        if t is not None:
            expira = t.expira.astimezone().strftime("%d/%m/%Y %H:%M")
            self.sesion.set(f"Token de {t.usuario} ({t.departamento}), expira {expira}\n{t.token[:16]}…")

    def generar(self):
        try:
            materias = int(self.materias.get())
            beca = float(self.beca.get())
        except ValueError:
            messagebox.showerror("Reinscripción", "Materias y beca deben ser números.", parent=self)
            return
        c = self._ejecutar("ProcesarCalculoReinscripcion",
                           lambda: self.cliente.reinscripcion(self.numero_control.get().strip(), materias, beca))
        if c is None:
            return
        self.comprobantes[c.folio] = c
        self.emitidos.insert("", 0, iid=c.folio, values=(c.folio, c.numeroControl, moneda(c.desglose.total), c.estatus))
        self.emitidos.selection_set(c.folio)
        self._mostrar(c)

    def _seleccionar_emitido(self, _evento):
        seleccion = self.emitidos.selection()
        if seleccion:
            self._mostrar(self.comprobantes[seleccion[0]])

    def _mostrar(self, c):
        d = c.desglose
        self.campos["folio"].set(c.folio)
        self.campos["alumno"].set(f"{c.nombreAlumno} ({c.numeroControl})")
        self.campos["emision"].set(c.fechaEmision.astimezone().strftime("%d/%m/%Y %H:%M"))
        self.campos["limite"].set(c.fechaLimitePago.strftime("%d/%m/%Y"))
        self.campos["solicitud"].set(f"{c.materiasSeleccionadas} materias, beca {c.porcentajeBeca:g} %")
        self.campos["promedio"].set(str(c.promedio) if c.promedio is not None else "Sin calificaciones registradas")
        self.desglose.delete(*self.desglose.get_children())
        filas = [
            ("Cuota base de reinscripción", moneda(d.cuotaBase)),
            (f"Materias incluidas en la cuota: {d.materiasIncluidas}", ""),
            (f"Materias extra: {d.materiasExtra} × {moneda(d.costoPorMateriaExtra)}", moneda(d.costoMateriasExtra)),
            ("Descuento por beca", ("−" if d.descuentoBeca else "") + moneda(d.descuentoBeca)),
            ("Adeudos pendientes", moneda(d.adeudosPendientes)),
            ("Total a pagar", moneda(d.total)),
        ]
        for concepto, importe in filas:
            self.desglose.insert("", "end", values=(concepto, importe))
        self.estatus.configure(text=c.estatus, fg=COLOR_ESTATUS.get(c.estatus, "#1d2330"))
        self.motivo.set(c.motivo)


if __name__ == "__main__":
    Aplicacion(ClienteFinanzas(cargar_config())).mainloop()
