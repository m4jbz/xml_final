package mx.tecnm.gestion.modelo;

import java.util.ArrayList;
import java.util.List;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "ResultadoRegistro", propOrder = {"exito", "codigoConfirmacion", "mensaje", "error"})
public class ResultadoRegistro {

    public boolean exito;

    public String codigoConfirmacion;

    @XmlElement(required = true)
    public String mensaje;

    /** Un elemento por cada violación del esquema, con línea y columna. */
    public List<String> error = new ArrayList<>();
}
