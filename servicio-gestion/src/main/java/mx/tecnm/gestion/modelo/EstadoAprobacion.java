package mx.tecnm.gestion.modelo;

import jakarta.xml.bind.annotation.XmlEnum;
import jakarta.xml.bind.annotation.XmlEnumValue;
import jakarta.xml.bind.annotation.XmlType;

@XmlType(name = "EstadoAprobacion")
@XmlEnum
public enum EstadoAprobacion {
    @XmlEnumValue("Acreditado") ACREDITADO,
    @XmlEnumValue("No Acreditado") NO_ACREDITADO
}
