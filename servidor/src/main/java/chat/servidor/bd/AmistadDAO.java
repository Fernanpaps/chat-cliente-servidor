package chat.servidor.bd;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Invitaciones de amistad y amistades (tablas invitaciones_amistad y amistades).
 * Todo queda en la BD, asi que sobrevive a reinicios del servidor.
 *
 * Cada amistad se guarda una sola vez; las consultas buscan en los dos ordenes.
 */
public class AmistadDAO {

    private static final String COLUMNAS = "id, remitente, destinatario, estado, fecha";

    private final BaseDatos bd;

    public AmistadDAO(BaseDatos bd) {
        this.bd = bd;
    }

    // ------------------------------------------------------------ invitaciones

    /** Guarda una invitacion nueva (PENDIENTE) y regresa su id. */
    public Invitacion crearInvitacion(String remitente, String destinatario) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO invitaciones_amistad (remitente, destinatario) VALUES (?, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, remitente);
            ps.setString(2, destinatario);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return buscarInvitacion(con, rs.getInt(1)).orElseThrow();
            }
        }
    }

    public Optional<Invitacion> buscarInvitacion(int id) throws SQLException {
        try (Connection con = bd.conectar()) {
            return buscarInvitacion(con, id);
        }
    }

    /** Invitacion PENDIENTE entre dos usuarios, en cualquier direccion. */
    public Optional<Invitacion> invitacionPendiente(String a, String b) throws SQLException {
        String sql = "SELECT " + COLUMNAS + " FROM invitaciones_amistad WHERE estado = 'PENDIENTE'"
                + " AND ((remitente = ? AND destinatario = ?) OR (remitente = ? AND destinatario = ?))";
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, a);
            ps.setString(2, b);
            ps.setString(3, b);
            ps.setString(4, a);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(leer(rs)) : Optional.empty();
            }
        }
    }

    /** Invitaciones PENDIENTES que le mandaron a este usuario (las mas viejas primero). */
    public List<Invitacion> recibidas(String usuario) throws SQLException {
        return lista("SELECT " + COLUMNAS + " FROM invitaciones_amistad WHERE destinatario = ?"
                + " AND estado = 'PENDIENTE' ORDER BY fecha, id", usuario);
    }

    /** Invitaciones PENDIENTES que este usuario mando. */
    public List<Invitacion> enviadas(String usuario) throws SQLException {
        return lista("SELECT " + COLUMNAS + " FROM invitaciones_amistad WHERE remitente = ?"
                + " AND estado = 'PENDIENTE' ORDER BY fecha, id", usuario);
    }

    /**
     * Acepta o rechaza una invitacion PENDIENTE. Si se acepta, crea la amistad
     * (todo en una transaccion).
     *
     * @return false si la invitacion ya no estaba pendiente
     */
    public boolean responder(int id, boolean aceptar) throws SQLException {
        try (Connection con = bd.conectar()) {
            con.setAutoCommit(false);
            try {
                Optional<Invitacion> inv = buscarInvitacion(con, id);
                if (inv.isEmpty() || !inv.get().pendiente()) {
                    con.rollback();
                    return false;
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE invitaciones_amistad SET estado = ?, fecha_respuesta = NOW()"
                        + " WHERE id = ? AND estado = 'PENDIENTE'")) {
                    ps.setString(1, aceptar ? "ACEPTADA" : "RECHAZADA");
                    ps.setInt(2, id);
                    if (ps.executeUpdate() == 0) {
                        con.rollback();
                        return false;
                    }
                }
                if (aceptar && !sonAmigos(con, inv.get().remitente(), inv.get().destinatario())) {
                    try (PreparedStatement ps = con.prepareStatement(
                            "INSERT INTO amistades (usuario_a, usuario_b) VALUES (?, ?)")) {
                        ps.setString(1, inv.get().remitente());
                        ps.setString(2, inv.get().destinatario());
                        ps.executeUpdate();
                    }
                }
                con.commit();
                return true;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // ------------------------------------------------------------ amistades

    public boolean sonAmigos(String a, String b) throws SQLException {
        try (Connection con = bd.conectar()) {
            return sonAmigos(con, a, b);
        }
    }

    /** Amigos de un usuario, en orden alfabetico. */
    public List<String> amigosDe(String usuario) throws SQLException {
        String sql = "SELECT usuario_b AS amigo FROM amistades WHERE usuario_a = ?"
                + " UNION SELECT usuario_a FROM amistades WHERE usuario_b = ? ORDER BY amigo";
        List<String> amigos = new ArrayList<>();
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, usuario);
            ps.setString(2, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    amigos.add(rs.getString(1));
                }
            }
        }
        return amigos;
    }

    /**
     * Elimina la amistad y TODA la conversacion del Chat de Amigos entre los dos
     * (requisito: al borrar un amigo se borra su conversacion). Todo en una transaccion.
     *
     * @return false si no eran amigos (y entonces no se borra nada)
     */
    public boolean eliminarAmistad(String a, String b) throws SQLException {
        try (Connection con = bd.conectar()) {
            con.setAutoCommit(false);
            try {
                int borradas;
                try (PreparedStatement ps = con.prepareStatement(
                        "DELETE FROM amistades WHERE (usuario_a = ? AND usuario_b = ?) OR (usuario_a = ? AND usuario_b = ?)")) {
                    ponerPareja(ps, a, b);
                    borradas = ps.executeUpdate();
                }
                if (borradas == 0) {
                    con.rollback();
                    return false;
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "DELETE FROM mensajes_amigos WHERE (remitente = ? AND destinatario = ?)"
                        + " OR (remitente = ? AND destinatario = ?)")) {
                    ponerPareja(ps, a, b);
                    ps.executeUpdate();
                }
                con.commit();
                return true;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    private static void ponerPareja(PreparedStatement ps, String a, String b) throws SQLException {
        ps.setString(1, a);
        ps.setString(2, b);
        ps.setString(3, b);
        ps.setString(4, a);
    }

    // ------------------------------------------------------------ utilidades

    private static boolean sonAmigos(Connection con, String a, String b) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT 1 FROM amistades WHERE (usuario_a = ? AND usuario_b = ?) OR (usuario_a = ? AND usuario_b = ?)")) {
            ps.setString(1, a);
            ps.setString(2, b);
            ps.setString(3, b);
            ps.setString(4, a);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static Optional<Invitacion> buscarInvitacion(Connection con, int id) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT " + COLUMNAS + " FROM invitaciones_amistad WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(leer(rs)) : Optional.empty();
            }
        }
    }

    private List<Invitacion> lista(String sql, String usuario) throws SQLException {
        List<Invitacion> lista = new ArrayList<>();
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(leer(rs));
                }
            }
        }
        return lista;
    }

    private static Invitacion leer(ResultSet rs) throws SQLException {
        return new Invitacion(rs.getInt("id"), rs.getString("remitente"), rs.getString("destinatario"),
                rs.getString("estado"), rs.getObject("fecha", LocalDateTime.class));
    }
}
