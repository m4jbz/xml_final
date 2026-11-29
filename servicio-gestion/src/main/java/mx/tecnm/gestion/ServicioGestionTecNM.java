package mx.tecnm.gestion;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;

import jakarta.jws.HandlerChain;
import jakarta.jws.WebMethod;
import jakarta.jws.WebParam;
import jakarta.jws.WebResult;
import jakarta.jws.WebService;
import jakarta.jws.soap.SOAPBinding;

import mx.tecnm.gestion.datos.RepositorioAlumnos;
import mx.tecnm.gestion.datos.RepositorioAlumnos.DatosAlumno;
import mx.tecnm.gestion.datos.RepositorioFinanzas;
import mx.tecnm.gestion.datos.RepositorioFinanzas.ComprobanteGuardado;
import mx.tecnm.gestion.datos.RepositorioSeguridad;
import mx.tecnm.gestion.datos.RepositorioSeguridad.Sesion;
import mx.tecnm.gestion.modelo.ComprobantePago;
import mx.tecnm.gestion.modelo.Credenciales;
import mx.tecnm.gestion.modelo.EstadoAprobacion;
import mx.tecnm.gestion.modelo.ListaMaterias;
import mx.tecnm.gestion.modelo.Materia;
import mx.tecnm.gestion.modelo.Ns;
import mx.tecnm.gestion.modelo.ResultadoRegistro;
import mx.tecnm.gestion.modelo.TokenAcceso;
import mx.tecnm.gestion.negocio.Adeudo;
import mx.tecnm.gestion.negocio.CalculadoraReinscripcion;
import mx.tecnm.gestion.negocio.ValidadorAlumnoXml;

/**
 * Servicio web SOAP 1.1, estilo Document/Literal wrapped.
 *
 * <p>El parámetro {@code credenciales} de las operaciones protegidas existe solo para que el WSDL declare
 * el {@code <soap:header>} y los clientes generados sepan enviarlo. La verificación del token la hace
 * {@link mx.tecnm.gestion.seguridad.ManejadorAutenticacion} antes de que se invoque el método.
 */
@WebService(serviceName = "ServicioGestionTecNM", portName = "ServicioGestionTecNMPort",
        name = "ServicioGestionTecNMPortType", targetNamespace = Ns.GESTION)
@SOAPBinding(style = SOAPBinding.Style.DOCUMENT, use = SOAPBinding.Use.LITERAL,
        parameterStyle = SOAPBinding.ParameterStyle.WRAPPED)
@HandlerChain(file = "manejadores.xml")
public class ServicioGestionTecNM {

    private static final Logger LOG = Logger.getLogger(ServicioGestionTecNM.class.getName());
    private static final DateTimeFormatter MARCA = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final RepositorioSeguridad seguridad = new RepositorioSeguridad();
    private final RepositorioAlumnos alumnos = new RepositorioAlumnos();
    private final RepositorioFinanzas finanzas = new RepositorioFinanzas();
    private final ValidadorAlumnoXml validador = new ValidadorAlumnoXml();

    @WebMethod(operationName = "AutenticarOperacion")
    @WebResult(name = "TokenAcceso")
    public TokenAcceso autenticarOperacion(
            @WebParam(name = "usuario") String usuario,
            @WebParam(name = "clave") String clave) throws ErrorServicio {
        try {
            Sesion s = seguridad.autenticar(usuario, clave)
                    .orElseThrow(() -> new ErrorServicio("CREDENCIALES_INVALIDAS",
                            "Usuario o clave incorrectos, o la cuenta está desactivada."));
            TokenAcceso t = new TokenAcceso();
            t.token = s.token();
            t.usuario = s.usuario();
            t.departamento = s.departamento();
            t.expira = xml(s.expira().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            return t;
        } catch (SQLException e) {
            throw errorInterno(e);
        }
    }

    @WebMethod(operationName = "RegistrarAlumnoYValidarXML")
    @WebResult(name = "ResultadoRegistro")
    public ResultadoRegistro registrarAlumnoYValidarXML(
            @WebParam(name = "Credenciales", targetNamespace = Ns.GESTION, header = true) Credenciales credenciales,
            @WebParam(name = "xmlAlumno") String xmlAlumno) throws ErrorServicio {
        ResultadoRegistro r = new ResultadoRegistro();
        ValidadorAlumnoXml.Resultado v = validador.validar(xmlAlumno);
        if (!v.valido()) {
            r.exito = false;
            r.mensaje = "El XML no cumple con Alumno.xsd. No se registró al alumno.";
            r.error.addAll(v.errores());
            return r;
        }
        try {
            if (!alumnos.insertar(v.alumno())) {
                r.exito = false;
                r.mensaje = "Ya existe un alumno con el número de control " + v.alumno().numeroControl() + ".";
                return r;
            }
        } catch (SQLException e) {
            throw errorInterno(e);
        }
        r.exito = true;
        r.codigoConfirmacion = "REG-" + LocalDateTime.now().format(MARCA)
                + "-" + v.alumno().numeroControl();
        r.mensaje = "Alumno registrado correctamente.";
        return r;
    }

    @WebMethod(operationName = "ProcesarCalculoReinscripcion")
    @WebResult(name = "ComprobantePago")
    public ComprobantePago procesarCalculoReinscripcion(
            @WebParam(name = "Credenciales", targetNamespace = Ns.GESTION, header = true) Credenciales credenciales,
            @WebParam(name = "numeroControl") String numeroControl,
            @WebParam(name = "materiasSeleccionadas") int materiasSeleccionadas,
            @WebParam(name = "porcentajeBeca") double porcentajeBeca) throws ErrorServicio {
        try {
            DatosAlumno alumno = buscarAlumno(numeroControl);
            List<Adeudo> adeudos = finanzas.adeudosSinPagar(alumno.numeroControl());
            var calculo = CalculadoraReinscripcion.calcular(materiasSeleccionadas, porcentajeBeca,
                    alumno.promedio(), adeudos, LocalDate.now());
            ComprobanteGuardado g = finanzas.guardar(alumno.numeroControl(), materiasSeleccionadas, porcentajeBeca,
                    alumno.promedio(), calculo.desglose(), calculo.estatus(), calculo.motivo(),
                    calculo.fechaLimitePago());

            ComprobantePago c = new ComprobantePago();
            c.folio = g.folio();
            c.numeroControl = alumno.numeroControl();
            c.nombreAlumno = alumno.nombreCompleto();
            c.fechaEmision = xml(g.fechaEmision().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            c.fechaLimitePago = xml(calculo.fechaLimitePago().toString());
            c.materiasSeleccionadas = materiasSeleccionadas;
            c.porcentajeBeca = porcentajeBeca;
            c.promedio = alumno.promedio();
            c.desglose = calculo.desglose();
            c.estatus = calculo.estatus();
            c.motivo = calculo.motivo();
            return c;
        } catch (SQLException e) {
            throw errorInterno(e);
        }
    }

    @WebMethod(operationName = "ConsultarHistorialAcademico")
    @WebResult(name = "ListaMaterias")
    public ListaMaterias consultarHistorialAcademico(
            @WebParam(name = "Credenciales", targetNamespace = Ns.GESTION, header = true) Credenciales credenciales,
            @WebParam(name = "numeroControl") String numeroControl) throws ErrorServicio {
        try {
            DatosAlumno alumno = buscarAlumno(numeroControl);
            ListaMaterias l = new ListaMaterias();
            l.numeroControl = alumno.numeroControl();
            l.nombreAlumno = alumno.nombreCompleto();
            l.carrera = alumno.carrera();
            l.semestre = alumno.semestre();
            l.promedio = alumno.promedio();
            l.materia = alumnos.historial(alumno.numeroControl());
            for (Materia m : l.materia) {
                if (m.estado == EstadoAprobacion.ACREDITADO) {
                    l.materiasAcreditadas++;
                } else {
                    l.materiasNoAcreditadas++;
                }
            }
            return l;
        } catch (SQLException e) {
            throw errorInterno(e);
        }
    }

    private DatosAlumno buscarAlumno(String numeroControl) throws SQLException, ErrorServicio {
        String nc = numeroControl == null ? "" : numeroControl.trim();
        return alumnos.buscar(nc).orElseThrow(() -> new ErrorServicio("ALUMNO_NO_ENCONTRADO",
                "No existe un alumno con el número de control '" + nc + "'."));
    }

    private static ErrorServicio errorInterno(SQLException e) {
        LOG.log(Level.SEVERE, "Error de base de datos", e);
        return new ErrorServicio("ERROR_BASE_DATOS", "Error al acceder a la base de datos.");
    }

    // DatatypeFactory no garantiza ser seguro entre hilos y Metro usa una sola instancia del endpoint.
    // OffsetDateTime.toString() omite los segundos cuando valen cero y xs:dateTime los exige, por eso
    // las marcas de tiempo llegan formateadas con ISO_OFFSET_DATE_TIME.
    private static XMLGregorianCalendar xml(String iso) {
        return DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar(iso);
    }
}
