package mx.tecnm.gestion.seguridad;

import java.sql.SQLException;
import java.util.Iterator;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.xml.namespace.QName;

import jakarta.xml.soap.Detail;
import jakarta.xml.soap.SOAPBody;
import jakarta.xml.soap.SOAPConstants;
import jakarta.xml.soap.SOAPElement;
import jakarta.xml.soap.SOAPException;
import jakarta.xml.soap.SOAPFactory;
import jakarta.xml.soap.SOAPFault;
import jakarta.xml.soap.SOAPHeader;
import jakarta.xml.soap.SOAPHeaderElement;
import jakarta.xml.soap.SOAPMessage;
import jakarta.xml.ws.handler.MessageContext;
import jakarta.xml.ws.handler.soap.SOAPHandler;
import jakarta.xml.ws.handler.soap.SOAPMessageContext;
import jakarta.xml.ws.soap.SOAPFaultException;

import mx.tecnm.gestion.datos.RepositorioSeguridad;
import mx.tecnm.gestion.modelo.Ns;

/**
 * Revisa el encabezado {@code <tec:Credenciales>} de cada petición antes de que llegue a
 * ServicioGestionTecNM. Si falta o el token no es válido responde con un soap:Fault de tipo Client
 * y la operación de negocio nunca se ejecuta.
 */
public class ManejadorAutenticacion implements SOAPHandler<SOAPMessageContext> {

    public static final QName CREDENCIALES = new QName(Ns.GESTION, "Credenciales");

    /** Única operación que se invoca sin token, porque es la que lo emite. */
    private static final String OPERACION_LIBRE = "AutenticarOperacion";

    // SOAPConstants.SOAP_SENDER_FAULT y SOAP_RECEIVER_FAULT son códigos de SOAP 1.2;
    // en un sobre SOAP 1.1 los equivalentes son Client y Server.
    private static final QName CLIENTE = new QName(SOAPConstants.URI_NS_SOAP_1_1_ENVELOPE, "Client", "soap");
    private static final QName SERVIDOR = new QName(SOAPConstants.URI_NS_SOAP_1_1_ENVELOPE, "Server", "soap");

    private static final Logger LOG = Logger.getLogger(ManejadorAutenticacion.class.getName());

    private final RepositorioSeguridad seguridad = new RepositorioSeguridad();

    @Override
    public boolean handleMessage(SOAPMessageContext contexto) {
        boolean saliente = (Boolean) contexto.get(MessageContext.MESSAGE_OUTBOUND_PROPERTY);
        if (saliente) {
            return true;
        }
        try {
            SOAPMessage mensaje = contexto.getMessage();
            if (OPERACION_LIBRE.equals(operacion(mensaje.getSOAPBody()))) {
                return true;
            }
            String token = token(mensaje.getSOAPHeader())
                    .orElseThrow(() -> rechazo("TOKEN_AUSENTE",
                            "La petición no incluye el encabezado <tec:Credenciales> con un <TokenAcceso>."));
            String usuario = seguridad.usuarioDelToken(token)
                    .orElseThrow(() -> rechazo("TOKEN_INVALIDO",
                            "El TokenAcceso no existe o ya expiró. Solicite uno nuevo con AutenticarOperacion."));
            LOG.fine(() -> "Petición autenticada de " + usuario);
            return true;
        } catch (SOAPException | SQLException e) {
            LOG.log(Level.SEVERE, "No se pudo verificar el encabezado de autenticación", e);
            throw falla(SERVIDOR, "ERROR_INTERNO",
                    "No fue posible verificar las credenciales en este momento.");
        }
    }

    private static String operacion(SOAPBody cuerpo) {
        Iterator<?> hijos = cuerpo.getChildElements();
        while (hijos.hasNext()) {
            if (hijos.next() instanceof SOAPElement e) {
                return e.getLocalName();
            }
        }
        return null;
    }

    private static Optional<String> token(SOAPHeader encabezado) {
        if (encabezado == null) {
            return Optional.empty();
        }
        Iterator<?> elementos = encabezado.examineAllHeaderElements();
        while (elementos.hasNext()) {
            SOAPHeaderElement e = (SOAPHeaderElement) elementos.next();
            if (!CREDENCIALES.equals(e.getElementQName())) {
                continue;
            }
            Iterator<?> hijos = e.getChildElements();
            while (hijos.hasNext()) {
                if (hijos.next() instanceof SOAPElement h && "TokenAcceso".equals(h.getLocalName())) {
                    String valor = h.getValue();
                    return valor == null || valor.isBlank() ? Optional.empty() : Optional.of(valor.trim());
                }
            }
        }
        return Optional.empty();
    }

    private static SOAPFaultException rechazo(String codigo, String mensaje) {
        return falla(CLIENTE, codigo, mensaje);
    }

    /** Construye un soap:Fault con faultcode, faultstring y un detalle {@code <tec:ErrorAutenticacion>}. */
    private static SOAPFaultException falla(QName codigoFalla, String codigo, String mensaje) {
        try {
            SOAPFactory fabrica = SOAPFactory.newInstance(SOAPConstants.SOAP_1_1_PROTOCOL);
            SOAPFault falla = fabrica.createFault(mensaje, codigoFalla);
            Detail detalle = falla.addDetail();
            SOAPElement error = detalle.addDetailEntry(new QName(Ns.GESTION, "ErrorAutenticacion", "tec"));
            error.addChildElement("codigo").addTextNode(codigo);
            error.addChildElement("mensaje").addTextNode(mensaje);
            return new SOAPFaultException(falla);
        } catch (SOAPException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public boolean handleFault(SOAPMessageContext contexto) {
        return true;
    }

    @Override
    public void close(MessageContext contexto) {
    }

    /** Declara que este nodo procesa Credenciales, así un mustUnderstand="1" no provoca un Fault de MustUnderstand. */
    @Override
    public Set<QName> getHeaders() {
        return Set.of(CREDENCIALES);
    }
}
