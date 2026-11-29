package mx.tecnm.catalogo.modelo;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;

/** businessEntity: quién provee el servicio. */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "PaginasBlancas", propOrder = {
        "entityKey", "departamento", "contactoNombre", "contactoCorreo", "contactoTelefono", "descripcion"})
public class PaginasBlancas {

    @XmlElement(required = true)
    public String entityKey;

    @XmlElement(required = true)
    public String departamento;

    @XmlElement(required = true)
    public String contactoNombre;

    @XmlElement(required = true)
    public String contactoCorreo;

    @XmlElement(required = true)
    public String contactoTelefono;

    @XmlElement(required = true)
    public String descripcion;
}
