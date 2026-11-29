package mx.tecnm.catalogo.modelo;

import java.util.ArrayList;
import java.util.List;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "ServicioRegistrado", propOrder = {"paginasBlancas", "paginasAmarillas", "paginaVerde"})
public class ServicioRegistrado {

    @XmlElement(required = true)
    public PaginasBlancas paginasBlancas;

    @XmlElement(required = true)
    public PaginasAmarillas paginasAmarillas;

    public List<PaginaVerde> paginaVerde = new ArrayList<>();
}
