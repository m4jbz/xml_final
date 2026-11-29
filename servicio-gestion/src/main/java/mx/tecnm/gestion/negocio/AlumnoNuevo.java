package mx.tecnm.gestion.negocio;

/** Expediente extraído de un XML que ya pasó la validación contra Alumno.xsd. */
public record AlumnoNuevo(String numeroControl, String apellidoPaterno, String apellidoMaterno, String nombre,
                          String domicilio, String telefono, String carrera, int semestre) {
}
