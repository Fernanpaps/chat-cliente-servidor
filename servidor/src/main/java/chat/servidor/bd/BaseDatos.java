package chat.servidor.bd;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Conexion con MySQL. Solo el servidor la usa.
 *
 * Cada operacion pide su propia conexion con {@link #conectar()} dentro de un
 * try-with-resources, asi varios clientes pueden usar la BD al mismo tiempo
 * sin pisarse:
 * <pre>
 * try (Connection con = bd.conectar();
 *      PreparedStatement ps = con.prepareStatement("SELECT ... WHERE usuario = ?")) {
 *     ps.setString(1, usuario);
 *     ...
 * }
 * </pre>
 *
 * Los datos salen de servidor.properties: bd.url, bd.usuario, bd.contrasena.
 */
public class BaseDatos {

    /** Parametros que evitan errores comunes al conectar con MySQL 8 en una red local. */
    private static final String PARAMETROS =
            "useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=UTF-8&connectTimeout=5000";

    private final String url;
    private final String usuario;
    private final String contrasena;

    public BaseDatos(Properties config) {
        this(config.getProperty("bd.url", "jdbc:mysql://localhost:3306/chat"),
                config.getProperty("bd.usuario", "root"),
                config.getProperty("bd.contrasena", ""));
    }

    public BaseDatos(String url, String usuario, String contrasena) {
        this.url = url.contains("?") ? url : url + "?" + PARAMETROS;
        this.usuario = usuario;
        this.contrasena = contrasena;
    }

    /** Abre una conexion nueva. Siempre cerrarla (try-with-resources). */
    public Connection conectar() throws SQLException {
        return DriverManager.getConnection(url, usuario, contrasena);
    }

    /**
     * Revisa que MySQL responda y que ya se haya ejecutado bd/esquema.sql.
     *
     * @throws SQLException con un mensaje que explica que hacer
     */
    public void verificar() throws SQLException {
        try (Connection con = conectar();
             ResultSet rs = con.getMetaData().getTables(con.getCatalog(), null, "usuarios", null)) {
            if (!rs.next()) {
                throw new SQLException("La base de datos no tiene tablas. Ejecuta bd/esquema.sql en MySQL.");
            }
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("Unknown database")) {
                throw new SQLException("No existe la base de datos 'chat'. Ejecuta bd/esquema.sql en MySQL.", e);
            }
            if (e.getMessage() != null && e.getMessage().contains("Access denied")) {
                throw new SQLException("MySQL rechazo el usuario o la contrasena. Revisa bd.usuario y"
                        + " bd.contrasena en servidor/servidor.properties.", e);
            }
            if (e.getMessage() != null && e.getMessage().contains("Communications link failure")) {
                throw new SQLException("No se pudo conectar a MySQL en " + url
                        + ". Revisa que el servicio de MySQL este iniciado.", e);
            }
            throw e;
        }
    }

    /** Direccion de la BD sin parametros, para mostrarla en la consola. */
    public String getDescripcion() {
        int i = url.indexOf('?');
        return (i < 0 ? url : url.substring(0, i)) + " (usuario " + usuario + ")";
    }
}
