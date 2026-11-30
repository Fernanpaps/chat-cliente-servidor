package chat.servidor.bd;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Operaciones sobre la tabla usuarios (cuentas, intentos fallidos, bloqueo).
 * La usan el modulo de acceso (integrante 4) y la lista global (integrante 5).
 *
 * Aqui no se calculan hashes: el modulo de acceso manda la contrasena ya
 * convertida en hash.
 */
public class UsuarioDAO {

    private final BaseDatos bd;

    public UsuarioDAO(BaseDatos bd) {
        this.bd = bd;
    }

    /**
     * Da de alta una cuenta nueva.
     *
     * @return false si ese nombre de usuario ya existe
     */
    public boolean crear(String usuario, String contrasenaHash, String preguntaSeguridad, String respuestaHash)
            throws SQLException {
        String sql = "INSERT INTO usuarios (usuario, contrasena_hash, pregunta_seguridad, respuesta_hash)"
                + " VALUES (?, ?, ?, ?)";
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, usuario);
            ps.setString(2, contrasenaHash);
            ps.setString(3, preguntaSeguridad);
            ps.setString(4, respuestaHash);
            ps.executeUpdate();
            return true;
        } catch (SQLIntegrityConstraintViolationException duplicado) {
            return false;
        }
    }

    public Optional<Usuario> buscar(String usuario) throws SQLException {
        String sql = "SELECT * FROM usuarios WHERE usuario = ?";
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(leer(rs)) : Optional.empty();
            }
        }
    }

    public boolean existe(String usuario) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement("SELECT 1 FROM usuarios WHERE usuario = ?")) {
            ps.setString(1, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Nombres de todos los usuarios registrados, en orden alfabetico. */
    public List<String> todos() throws SQLException {
        List<String> lista = new ArrayList<>();
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement("SELECT usuario FROM usuarios ORDER BY usuario");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(rs.getString(1));
            }
        }
        return lista;
    }

    /**
     * Suma un intento fallido de login.
     *
     * @return cuantos intentos fallidos lleva ahora (0 si el usuario no existe)
     */
    public int registrarFallo(String usuario) throws SQLException {
        try (Connection con = bd.conectar()) {
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE usuarios SET intentos_fallidos = intentos_fallidos + 1 WHERE usuario = ?")) {
                ps.setString(1, usuario);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT intentos_fallidos FROM usuarios WHERE usuario = ?")) {
                ps.setString(1, usuario);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        }
    }

    /** Bloquea la cuenta (queda guardado aunque se reinicie el servidor). */
    public void bloquear(String usuario) throws SQLException {
        actualizar("UPDATE usuarios SET bloqueado = TRUE, fecha_bloqueo = NOW() WHERE usuario = ?", usuario);
    }

    /** Desbloquea la cuenta y pone los intentos fallidos en 0. */
    public void desbloquear(String usuario) throws SQLException {
        actualizar("UPDATE usuarios SET bloqueado = FALSE, fecha_bloqueo = NULL, intentos_fallidos = 0"
                + " WHERE usuario = ?", usuario);
    }

    /** Despues de un login correcto: intentos en 0 y guarda la hora de conexion. */
    public void registrarConexion(String usuario) throws SQLException {
        actualizar("UPDATE usuarios SET intentos_fallidos = 0, ultima_conexion = NOW() WHERE usuario = ?",
                usuario);
    }

    public void cambiarContrasena(String usuario, String contrasenaHash) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement(
                     "UPDATE usuarios SET contrasena_hash = ? WHERE usuario = ?")) {
            ps.setString(1, contrasenaHash);
            ps.setString(2, usuario);
            ps.executeUpdate();
        }
    }

    /**
     * Borra la cuenta. Por las llaves foraneas (ON DELETE CASCADE) se borran
     * tambien sus amistades, invitaciones, mensajes y membresias de grupos.
     */
    public boolean eliminar(String usuario) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement("DELETE FROM usuarios WHERE usuario = ?")) {
            ps.setString(1, usuario);
            return ps.executeUpdate() > 0;
        }
    }

    private void actualizar(String sql, String usuario) throws SQLException {
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, usuario);
            ps.executeUpdate();
        }
    }

    private static Usuario leer(ResultSet rs) throws SQLException {
        return new Usuario(
                rs.getString("usuario"),
                rs.getString("contrasena_hash"),
                rs.getString("pregunta_seguridad"),
                rs.getString("respuesta_hash"),
                rs.getInt("intentos_fallidos"),
                rs.getBoolean("bloqueado"),
                rs.getObject("fecha_bloqueo", LocalDateTime.class),
                rs.getObject("creado_en", LocalDateTime.class),
                rs.getObject("ultima_conexion", LocalDateTime.class));
    }
}
