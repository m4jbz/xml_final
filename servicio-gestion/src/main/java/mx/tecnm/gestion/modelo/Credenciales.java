package mx.tecnm.gestion.modelo;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;

/** Contenido del encabezado {@code <soap:Header><tec:Credenciales>}. */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "Credenciales", propOrder = {"tokenAcceso"})
public class Credenciales {

    @XmlElement(name = "TokenAcceso", required = true)
    public String tokenAcceso;
}
