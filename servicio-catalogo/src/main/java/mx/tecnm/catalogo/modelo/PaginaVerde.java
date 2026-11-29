package mx.tecnm.catalogo.modelo;

import javax.xml.datatype.XMLGregorianCalendar;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlSchemaType;
import jakarta.xml.bind.annotation.XmlType;

/** bindingTemplate: dónde está el contrato WSDL de una versión del servicio. */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "PaginaVerde", propOrder = {"bindingKey", "urlWsdl", "version", "activo", "fechaRegistro"})
public class PaginaVerde {

    @XmlElement(required = true)
    public String bindingKey;

    @XmlElement(required = true)
    public String urlWsdl;

    @XmlElement(required = true)
    public String version;

    public boolean activo;

    @XmlElement(required = true)
    @XmlSchemaType(name = "dateTime")
    public XMLGregorianCalendar fechaRegistro;
}
