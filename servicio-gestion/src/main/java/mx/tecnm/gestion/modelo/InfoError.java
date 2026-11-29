package mx.tecnm.gestion.modelo;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;

/** Contenido de {@code <detail>} en los soap:Fault de negocio declarados en el WSDL. */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "InfoError", propOrder = {"codigo", "mensaje"})
public class InfoError {

    @XmlElement(required = true)
    public String codigo;

    @XmlElement(required = true)
    public String mensaje;

    public InfoError() {
    }

    public InfoError(String codigo, String mensaje) {
        this.codigo = codigo;
        this.mensaje = mensaje;
    }
}
