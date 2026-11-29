package mx.tecnm.gestion.datos;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.Optional;

public final class RepositorioSeguridad {

    public record Sesion(String token, String usuario, String departamento, OffsetDateTime expira) {
    }

    private static final SecureRandom ALEATORIO = new SecureRandom();

    /** Devuelve una sesión nueva si el usuario existe, está activo y la clave coincide con su hash bcrypt. */
    public Optional<Sesion> autenticar(String usuario, String clave) throws SQLException {
        String consulta = """
                SELECT usuario, departamento FROM seguridad.credencial
                WHERE usuario = ? AND activo AND clave_hash = crypt(?, clave_hash)
                """;
        String insercion = """
                INSERT INTO seguridad.token (token, usuario, expira)
                VALUES (?, ?, now() + interval '8 hours')
                RETURNING expira
                """;
        try (Connection c = BaseDatos.conexion()) {
            String departamento;
            try (PreparedStatement ps = c.prepareStatement(consulta)) {
                ps.setString(1, usuario);
                ps.setString(2, clave);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    departamento = rs.getString("departamento");
                }
            }
            byte[] bytes = new byte[32];
            ALEATORIO.nextBytes(bytes);
            String token = HexFormat.of().formatHex(bytes);
            try (PreparedStatement ps = c.prepareStatement(insercion)) {
                ps.setString(1, token);
                ps.setString(2, usuario);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return Optional.of(new Sesion(token, usuario, departamento,
                            rs.getObject("expira", OffsetDateTime.class)));
                }
            }
        }
    }

    /** Usuario dueño del token si existe y no ha expirado. */
    public Optional<String> usuarioDelToken(String token) throws SQLException {
        String sql = "SELECT usuario FROM seguridad.token WHERE token = ? AND expira > now()";
        try (Connection c = BaseDatos.conexion(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, token);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
            }
        }
    }
}
