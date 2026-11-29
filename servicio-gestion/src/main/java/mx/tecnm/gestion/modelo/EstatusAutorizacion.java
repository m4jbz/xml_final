package mx.tecnm.gestion.modelo;

import jakarta.xml.bind.annotation.XmlEnum;
import jakarta.xml.bind.annotation.XmlEnumValue;
import jakarta.xml.bind.annotation.XmlType;

@XmlType(name = "EstatusAutorizacion")
@XmlEnum
public enum EstatusAutorizacion {
    @XmlEnumValue("Autorizado") AUTORIZADO("Autorizado"),
    @XmlEnumValue("No autorizado") NO_AUTORIZADO("No autorizado"),
    @XmlEnumValue("En Proceso") EN_PROCESO("En Proceso");

    private final String texto;

    EstatusAutorizacion(String texto) {
        this.texto = texto;
    }

    public String texto() {
        return texto;
    }
}
