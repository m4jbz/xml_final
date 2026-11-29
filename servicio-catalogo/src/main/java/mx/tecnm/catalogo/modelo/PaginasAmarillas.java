package mx.tecnm.catalogo.modelo;

import java.util.ArrayList;
import java.util.List;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;

/** businessService con su categoryBag: qué hace el servicio y en qué categorías se clasifica. */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "PaginasAmarillas", propOrder = {"serviceKey", "nombreServicio", "descripcion", "categoria"})
public class PaginasAmarillas {

    @XmlElement(required = true)
    public String serviceKey;

    @XmlElement(required = true)
    public String nombreServicio;

    @XmlElement(required = true)
    public String descripcion;

    public List<String> categoria = new ArrayList<>();
}
