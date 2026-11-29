package mx.tecnm.gestion.modelo;

import java.math.BigDecimal;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "Materia", propOrder = {"clave", "nombre", "creditos", "periodo", "calificacion", "estado"})
public class Materia {

    @XmlElement(required = true)
    public String clave;

    @XmlElement(required = true)
    public String nombre;

    public int creditos;

    @XmlElement(required = true)
    public String periodo;

    @XmlElement(required = true)
    public BigDecimal calificacion;

    @XmlElement(required = true)
    public EstadoAprobacion estado;
}
