package mx.tecnm.gestion.datos;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import mx.tecnm.gestion.modelo.EstadoAprobacion;
import mx.tecnm.gestion.modelo.Materia;
import mx.tecnm.gestion.negocio.AlumnoNuevo;

public final class RepositorioAlumnos {

    public record DatosAlumno(String numeroControl, String nombreCompleto, String carrera, int semestre,
                              BigDecimal promedio) {
    }

    public static final BigDecimal CALIFICACION_APROBATORIA = new BigDecimal("70");
    private static final String VIOLACION_UNICIDAD = "23505";

    /** Devuelve false si ya existe un alumno con ese número de control. */
    public boolean insertar(AlumnoNuevo a) throws SQLException {
        String sql = """
                INSERT INTO escolar.alumno (numero_control, apellido_paterno, apellido_materno, nombre,
                                            domicilio, telefono, clave_carrera, semestre)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection c = BaseDatos.conexion(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, a.numeroControl());
            ps.setString(2, a.apellidoPaterno());
            if (a.apellidoMaterno() == null) {
                ps.setNull(3, Types.VARCHAR);
            } else {
                ps.setString(3, a.apellidoMaterno());
            }
            ps.setString(4, a.nombre());
            ps.setString(5, a.domicilio());
            ps.setString(6, a.telefono());
            ps.setString(7, a.carrera());
            ps.setInt(8, a.semestre());
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            if (VIOLACION_UNICIDAD.equals(e.getSQLState())) {
                return false;
            }
            throw e;
        }
    }

    /** El promedio se calcula sobre todas las calificaciones registradas; es nulo si no hay ninguna. */
    public Optional<DatosAlumno> buscar(String numeroControl) throws SQLException {
        String sql = """
                SELECT a.numero_control,
                       concat_ws(' ', a.nombre, a.apellido_paterno, a.apellido_materno) AS nombre_completo,
                       c.nombre AS carrera, a.semestre,
                       (SELECT round(avg(h.calificacion), 2) FROM escolar.historial h
                         WHERE h.numero_control = a.numero_control) AS promedio
                FROM escolar.alumno a
                JOIN escolar.carrera c ON c.clave = a.clave_carrera
                WHERE a.numero_control = ?
                """;
        try (Connection c = BaseDatos.conexion(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, numeroControl);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new DatosAlumno(rs.getString("numero_control"), rs.getString("nombre_completo"),
                        rs.getString("carrera"), rs.getInt("semestre"), rs.getBigDecimal("promedio")));
            }
        }
    }

    public List<Materia> historial(String numeroControl) throws SQLException {
        String sql = """
                SELECT m.clave, m.nombre, m.creditos, h.periodo, h.calificacion
                FROM escolar.historial h
                JOIN escolar.materia m ON m.clave = h.clave_materia
                WHERE h.numero_control = ?
                ORDER BY h.id
                """;
        List<Materia> lista = new ArrayList<>();
        try (Connection c = BaseDatos.conexion(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, numeroControl);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Materia m = new Materia();
                    m.clave = rs.getString("clave");
                    m.nombre = rs.getString("nombre");
                    m.creditos = rs.getInt("creditos");
                    m.periodo = rs.getString("periodo");
                    m.calificacion = rs.getBigDecimal("calificacion");
                    m.estado = m.calificacion.compareTo(CALIFICACION_APROBATORIA) >= 0
                            ? EstadoAprobacion.ACREDITADO : EstadoAprobacion.NO_ACREDITADO;
                    lista.add(m);
                }
            }
        }
        return lista;
    }
}
