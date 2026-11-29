package mx.tecnm.gestion.negocio;

import java.io.IOException;
import java.io.StringReader;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.sax.SAXSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;

import org.w3c.dom.Element;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.XMLReader;

import mx.tecnm.gestion.modelo.Ns;

/** Valida el expediente recibido como cadena contra el Alumno.xsd empaquetado en el servidor. */
public final class ValidadorAlumnoXml {

    public record Resultado(List<String> errores, AlumnoNuevo alumno) {
        public boolean valido() {
            return errores.isEmpty();
        }
    }

    private static final String DISALLOW_DOCTYPE = "http://apache.org/xml/features/disallow-doctype-decl";

    private final Schema esquema;

    public ValidadorAlumnoXml() {
        URL xsd = ValidadorAlumnoXml.class.getResource("/esquemas/Alumno.xsd");
        if (xsd == null) {
            throw new IllegalStateException("No se encontró /esquemas/Alumno.xsd en el classpath");
        }
        try {
            SchemaFactory fabrica = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            fabrica.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            this.esquema = fabrica.newSchema(xsd);
        } catch (SAXException e) {
            throw new IllegalStateException("Alumno.xsd no es un esquema válido", e);
        }
    }

    public Resultado validar(String xml) {
        List<String> errores = new ArrayList<>();
        if (xml == null || xml.isBlank()) {
            errores.add("La cadena XML está vacía");
            return new Resultado(errores, null);
        }

        try {
            Validator validador = esquema.newValidator();
            validador.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            validador.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            validador.setErrorHandler(new Recolector(errores));
            validador.validate(new SAXSource(lectorSeguro(), new InputSource(new StringReader(xml))));
        } catch (SAXParseException e) {
            // Error de buena formación: el recolector ya lo registró y el análisis no puede continuar.
        } catch (SAXException | IOException | ParserConfigurationException e) {
            errores.add("No se pudo procesar el XML: " + e.getMessage());
        }

        if (!errores.isEmpty()) {
            return new Resultado(errores, null);
        }
        try {
            return new Resultado(errores, extraer(xml));
        } catch (Exception e) {
            errores.add("No se pudo leer el XML validado: " + e.getMessage());
            return new Resultado(errores, null);
        }
    }

    // El validador no rechaza por sí mismo un DOCTYPE; con este lector se bloquean
    // entidades externas (XXE) y expansiones de entidades internas.
    private static XMLReader lectorSeguro() throws ParserConfigurationException, SAXException {
        SAXParserFactory fabrica = SAXParserFactory.newInstance();
        fabrica.setNamespaceAware(true);
        fabrica.setFeature(DISALLOW_DOCTYPE, true);
        fabrica.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        return fabrica.newSAXParser().getXMLReader();
    }

    private static AlumnoNuevo extraer(String xml) throws Exception {
        DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
        fabrica.setNamespaceAware(true);
        fabrica.setFeature(DISALLOW_DOCTYPE, true);
        fabrica.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        Element raiz = fabrica.newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml)))
                .getDocumentElement();
        return new AlumnoNuevo(
                texto(raiz, "NumeroControl"),
                texto(raiz, "ApellidoPaterno"),
                texto(raiz, "ApellidoMaterno"),
                texto(raiz, "Nombre"),
                texto(raiz, "Domicilio"),
                texto(raiz, "Telefono"),
                texto(raiz, "Carrera"),
                Integer.parseInt(texto(raiz, "Semestre")));
    }

    /** Los tipos del esquema derivan de xs:token, así que se aplica el mismo colapso de espacios. */
    private static String texto(Element raiz, String nombre) {
        var nodos = raiz.getElementsByTagNameNS(Ns.ALUMNO, nombre);
        if (nodos.getLength() == 0) {
            return null;
        }
        return nodos.item(0).getTextContent().trim().replaceAll("\\s+", " ");
    }

    private record Recolector(List<String> errores) implements ErrorHandler {
        @Override
        public void warning(SAXParseException e) {
        }

        @Override
        public void error(SAXParseException e) {
            errores.add(formatear(e));
        }

        @Override
        public void fatalError(SAXParseException e) throws SAXParseException {
            errores.add(formatear(e));
            throw e;
        }

        private static String formatear(SAXParseException e) {
            return "Línea " + e.getLineNumber() + ", columna " + e.getColumnNumber() + ": " + e.getMessage();
        }
    }
}
