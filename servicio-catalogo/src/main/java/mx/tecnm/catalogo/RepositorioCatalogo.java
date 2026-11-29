package mx.tecnm.catalogo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;
import javax.xml.datatype.DatatypeFactory;

import mx.tecnm.catalogo.modelo.PaginaVerde;
import mx.tecnm.catalogo.modelo.PaginasAmarillas;
import mx.tecnm.catalogo.modelo.PaginasBlancas;
import mx.tecnm.catalogo.modelo.ServicioRegistrado;


/** Consultas sobre el esquema uddi, el pool lo define Tomcat en conf/Catalina/localhost/servicio-catalogo.xml. */
public final class RepositorioCatalogo {

    private static volatile DataSource fuente;

    private static Connection conexion() throws SQLException {
        DataSource ds = fuente;
        if (ds == null) {
            try {
                ds = (DataSource) new InitialContext().lookup("java:comp/env/jdbc/tecnm");
            } catch (NamingException e) {
                throw new SQLException("No existe el recurso JNDI jdbc/tecnm", e);
            }
            fuente = ds;
        }
        return ds.getConnection();
    }

    public List<String> categorias() throws SQLException {
        List<String> lista = new ArrayList<>();
        try (Connection c = conexion();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT DISTINCT categoria FROM uddi.servicio_categoria ORDER BY categoria");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(rs.getString(1));
            }
        }
        return lista;
    }

    /** Servicios clasificados en la categoría, cada uno solo con su binding vigente. */
    public List<ServicioRegistrado> buscarPorCategoria(String categoria) throws SQLException {
        String sql = """
                SELECT DISTINCT sc.service_key, s.nombre
                FROM uddi.servicio_categoria sc
                JOIN uddi.business_service s USING (service_key)
                WHERE lower(sc.categoria) = lower(?)
                ORDER BY s.nombre
                """;
        List<ServicioRegistrado> lista = new ArrayList<>();
        try (Connection c = conexion(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, categoria.trim());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(armar(c, rs.getObject("service_key", UUID.class), true));
                }
            }
        }
        return lista;
    }

    /** El servicio con todas sus versiones registradas, vigentes o no. */
    public Optional<ServicioRegistrado> detalle(String nombreServicio) throws SQLException {
        try (Connection c = conexion()) {
            Optional<UUID> clave = claveDe(c, nombreServicio);
            return clave.isEmpty() ? Optional.empty() : Optional.of(armar(c, clave.get(), false));
        }
    }

    /** Desactiva el binding vigente y deja como único activo el de la URL indicada, creándolo si no existe. */
    public Optional<ServicioRegistrado> actualizarEndpoint(String nombreServicio, String urlWsdl, String version)
            throws SQLException {
        try (Connection c = conexion()) {
            c.setAutoCommit(false);
            try {
                Optional<UUID> clave = claveDe(c, nombreServicio);
                if (clave.isEmpty()) {
                    c.rollback();
                    return Optional.empty();
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE uddi.binding_template SET activo = false WHERE service_key = ? AND activo")) {
                    ps.setObject(1, clave.get());
                    ps.executeUpdate();
                }
                String upsert = """
                        INSERT INTO uddi.binding_template (service_key, url_wsdl, version, activo)
                        VALUES (?, ?, ?, true)
                        ON CONFLICT (service_key, url_wsdl)
                        DO UPDATE SET version = EXCLUDED.version, activo = true, fecha_registro = now()
                        """;
                try (PreparedStatement ps = c.prepareStatement(upsert)) {
                    ps.setObject(1, clave.get());
                    ps.setString(2, urlWsdl);
                    ps.setString(3, version);
                    ps.executeUpdate();
                }
                ServicioRegistrado r = armar(c, clave.get(), false);
                c.commit();
                return Optional.of(r);
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    private static Optional<UUID> claveDe(Connection c, String nombreServicio) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT service_key FROM uddi.business_service WHERE nombre = ?")) {
            ps.setString(1, nombreServicio == null ? "" : nombreServicio.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getObject(1, UUID.class)) : Optional.empty();
            }
        }
    }

    private static ServicioRegistrado armar(Connection c, UUID serviceKey, boolean soloActivo) throws SQLException {
        ServicioRegistrado r = new ServicioRegistrado();
        String sql = """
                SELECT e.entity_key, e.nombre_departamento, e.contacto_nombre, e.contacto_correo,
                       e.contacto_telefono, e.descripcion AS descripcion_entidad,
                       s.service_key, s.nombre, s.descripcion AS descripcion_servicio
                FROM uddi.business_service s
                JOIN uddi.business_entity e USING (entity_key)
                WHERE s.service_key = ?
                """;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setObject(1, serviceKey);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                PaginasBlancas b = new PaginasBlancas();
                b.entityKey = "uddi:" + rs.getString("entity_key");
                b.departamento = rs.getString("nombre_departamento");
                b.contactoNombre = rs.getString("contacto_nombre");
                b.contactoCorreo = rs.getString("contacto_correo");
                b.contactoTelefono = rs.getString("contacto_telefono");
                b.descripcion = rs.getString("descripcion_entidad");
                r.paginasBlancas = b;

                PaginasAmarillas a = new PaginasAmarillas();
                a.serviceKey = "uddi:" + rs.getString("service_key");
                a.nombreServicio = rs.getString("nombre");
                a.descripcion = rs.getString("descripcion_servicio");
                r.paginasAmarillas = a;
            }
        }
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT categoria FROM uddi.servicio_categoria WHERE service_key = ? ORDER BY categoria")) {
            ps.setObject(1, serviceKey);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    r.paginasAmarillas.categoria.add(rs.getString(1));
                }
            }
        }
        String verdes = """
                SELECT binding_key, url_wsdl, version, activo, fecha_registro
                FROM uddi.binding_template
                WHERE service_key = ? AND (activo OR NOT ?)
                ORDER BY activo DESC, fecha_registro DESC
                """;
        try (PreparedStatement ps = c.prepareStatement(verdes)) {
            ps.setObject(1, serviceKey);
            ps.setBoolean(2, soloActivo);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PaginaVerde v = new PaginaVerde();
                    v.bindingKey = "uddi:" + rs.getString("binding_key");
                    v.urlWsdl = rs.getString("url_wsdl");
                    v.version = rs.getString("version");
                    v.activo = rs.getBoolean("activo");
                    v.fechaRegistro = DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar(
                            rs.getObject("fecha_registro", OffsetDateTime.class)
                                    .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
                    r.paginaVerde.add(v);
                }
            }
        }
        return r;
    }
}
