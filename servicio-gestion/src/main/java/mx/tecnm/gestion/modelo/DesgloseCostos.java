package mx.tecnm.gestion.modelo;

import java.math.BigDecimal;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "DesgloseCostos", propOrder = {
        "cuotaBase", "materiasIncluidas", "materiasExtra", "costoPorMateriaExtra",
        "costoMateriasExtra", "descuentoBeca", "adeudosPendientes", "total"})
public class DesgloseCostos {

    @XmlElement(required = true)
    public BigDecimal cuotaBase;

    public int materiasIncluidas;

    public int materiasExtra;

    @XmlElement(required = true)
    public BigDecimal costoPorMateriaExtra;

    @XmlElement(required = true)
    public BigDecimal costoMateriasExtra;

    @XmlElement(required = true)
    public BigDecimal descuentoBeca;

    @XmlElement(required = true)
    public BigDecimal adeudosPendientes;

    @XmlElement(required = true)
    public BigDecimal total;
}
