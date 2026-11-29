package mx.tecnm.gestion.modelo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "ListaMaterias", propOrder = {
        "numeroControl", "nombreAlumno", "carrera", "semestre", "promedio",
        "materiasAcreditadas", "materiasNoAcreditadas", "materia"})
public class ListaMaterias {

    @XmlElement(required = true)
    public String numeroControl;

    @XmlElement(required = true)
    public String nombreAlumno;

    @XmlElement(required = true)
    public String carrera;

    public int semestre;

    @XmlElement(nillable = true)
    public BigDecimal promedio;

    public int materiasAcreditadas;

    public int materiasNoAcreditadas;

    public List<Materia> materia = new ArrayList<>();
}
