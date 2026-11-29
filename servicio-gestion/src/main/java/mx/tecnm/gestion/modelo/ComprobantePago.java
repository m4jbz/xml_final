package mx.tecnm.gestion.modelo;

import java.math.BigDecimal;

import javax.xml.datatype.XMLGregorianCalendar;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlSchemaType;
import jakarta.xml.bind.annotation.XmlType;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "ComprobantePago", propOrder = {
        "folio", "numeroControl", "nombreAlumno", "fechaEmision", "fechaLimitePago",
        "materiasSeleccionadas", "porcentajeBeca", "promedio", "desglose", "estatus", "motivo"})
public class ComprobantePago {

    @XmlElement(required = true)
    public String folio;

    @XmlElement(required = true)
    public String numeroControl;

    @XmlElement(required = true)
    public String nombreAlumno;

    @XmlElement(required = true)
    @XmlSchemaType(name = "dateTime")
    public XMLGregorianCalendar fechaEmision;

    @XmlElement(required = true)
    @XmlSchemaType(name = "date")
    public XMLGregorianCalendar fechaLimitePago;

    public int materiasSeleccionadas;

    public double porcentajeBeca;

    /** Nulo cuando el alumno todavía no tiene calificaciones. */
    @XmlElement(nillable = true)
    public BigDecimal promedio;

    @XmlElement(required = true)
    public DesgloseCostos desglose;

    @XmlElement(required = true)
    public EstatusAutorizacion estatus;

    @XmlElement(required = true)
    public String motivo;
}
