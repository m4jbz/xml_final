package mx.tecnm.gestion.modelo;

import javax.xml.datatype.XMLGregorianCalendar;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlSchemaType;
import jakarta.xml.bind.annotation.XmlType;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "TokenAcceso", propOrder = {"token", "usuario", "departamento", "expira"})
public class TokenAcceso {

    @XmlElement(required = true)
    public String token;

    @XmlElement(required = true)
    public String usuario;

    @XmlElement(required = true)
    public String departamento;

    @XmlElement(required = true)
    @XmlSchemaType(name = "dateTime")
    public XMLGregorianCalendar expira;
}
