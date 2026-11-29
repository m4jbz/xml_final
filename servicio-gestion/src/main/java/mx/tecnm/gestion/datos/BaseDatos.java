package mx.tecnm.gestion.datos;

import java.sql.Connection;
import java.sql.SQLException;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

/** Pool de conexiones definido por Tomcat en conf/Catalina/localhost/servicio-gestion.xml. */
public final class BaseDatos {

    private static final String JNDI = "java:comp/env/jdbc/tecnm";
    private static volatile DataSource fuente;

    private BaseDatos() {
    }

    public static Connection conexion() throws SQLException {
        DataSource ds = fuente;
        if (ds == null) {
            try {
                ds = (DataSource) new InitialContext().lookup(JNDI);
            } catch (NamingException e) {
                throw new SQLException("No existe el recurso JNDI " + JNDI, e);
            }
            fuente = ds;
        }
        return ds.getConnection();
    }
}
