package chat.servidor.bd;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Mensajes del Chat de Amigos (tabla mensajes_amigos). Se guardan siempre,
 * tambien si el destinatario esta desconectado; {@code entregado} indica si
 * ya los recibio.
 */
public class MensajeAmigoDAO {

    private final BaseDatos bd;

    public MensajeAmigoDAO(BaseDatos bd) {
        this.bd = bd;
    }

    /** Guarda un mensaje y lo regresa con su id y la fecha que puso MySQL. */
    public MensajeGuardado guardar(String remitente, String destinatario, String texto, boolean entregado)
            throws SQLException {
        return guardar(remitente, destinatario, texto, entregado, null);
    }

    /**
     * Guarda un mensaje; si {@code invitacionGrupo} no es null, el mensaje es una
     * invitacion a un grupo que se manda por el chat de amigos.
     */
    public MensajeGuardado guardar(String remitente, String destinatario, String texto, boolean entregado,
            Integer invitacionGrupo) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO mensajes_amigos (remitente, destinatario, texto, entregado, invitacion_grupo)"
                     + " VALUES (?, ?, ?, ?, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, remitente);
            ps.setString(2, destinatario);
            ps.setString(3, texto);
            ps.setBoolean(4, entregado);
            ps.setObject(5, invitacionGrupo);
            ps.executeUpdate();
            long id;
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                id = rs.getLong(1);
            }
            try (PreparedStatement q = con.prepareStatement("SELECT fecha FROM mensajes_amigos WHERE id = ?")) {
                q.setLong(1, id);
                try (ResultSet rs = q.executeQuery()) {
                    rs.next();
                    return new MensajeGuardado(id, remitente, destinatario, texto,
                            rs.getObject(1, LocalDateTime.class), invitacionGrupo,
                            invitacionGrupo == null ? null : "PENDIENTE");
                }
            }
        }
    }

    /** Ultimos {@code limite} mensajes entre dos amigos, del mas viejo al mas nuevo. */
    public List<MensajeGuardado> historial(String a, String b, int limite) throws SQLException {
        String sql = "SELECT m.id, m.remitente, m.destinatario, m.texto, m.fecha, m.invitacion_grupo, ig.estado"
                + " FROM mensajes_amigos m LEFT JOIN invitaciones_grupo ig ON ig.id = m.invitacion_grupo"
                + " WHERE (m.remitente = ? AND m.destinatario = ?) OR (m.remitente = ? AND m.destinatario = ?)"
                + " ORDER BY m.fecha DESC, m.id DESC LIMIT ?";
        List<MensajeGuardado> lista = new ArrayList<>();
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, a);
            ps.setString(2, b);
            ps.setString(3, b);
            ps.setString(4, a);
            ps.setInt(5, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(leer(rs));
                }
            }
        }
        Collections.reverse(lista);
        return lista;
    }

    /** Mensajes que le mandaron a este usuario y todavia no recibe (de todos sus amigos). */
    public List<MensajeGuardado> noEntregados(String destinatario) throws SQLException {
        String sql = "SELECT m.id, m.remitente, m.destinatario, m.texto, m.fecha, m.invitacion_grupo, ig.estado"
                + " FROM mensajes_amigos m LEFT JOIN invitaciones_grupo ig ON ig.id = m.invitacion_grupo"
                + " WHERE m.destinatario = ? AND m.entregado = FALSE ORDER BY m.fecha, m.id";
        List<MensajeGuardado> lista = new ArrayList<>();
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, destinatario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(leer(rs));
                }
            }
        }
        return lista;
    }

    /** Marca como recibidos los mensajes de {@code remitente} para {@code destinatario}. */
    public int marcarEntregados(String remitente, String destinatario) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement(
                     "UPDATE mensajes_amigos SET entregado = TRUE"
                     + " WHERE remitente = ? AND destinatario = ? AND entregado = FALSE")) {
            ps.setString(1, remitente);
            ps.setString(2, destinatario);
            return ps.executeUpdate();
        }
    }

    /** Si el envio fallo, el mensaje vuelve a quedar como no recibido. */
    public void marcarPendiente(long id) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement("UPDATE mensajes_amigos SET entregado = FALSE WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    /** Borra toda la conversacion entre dos usuarios (al terminar la amistad). */
    public int borrarConversacion(String a, String b) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement("DELETE FROM mensajes_amigos"
                     + " WHERE (remitente = ? AND destinatario = ?) OR (remitente = ? AND destinatario = ?)")) {
            ps.setString(1, a);
            ps.setString(2, b);
            ps.setString(3, b);
            ps.setString(4, a);
            return ps.executeUpdate();
        }
    }

    private static MensajeGuardado leer(ResultSet rs) throws SQLException {
        return new MensajeGuardado(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getObject(5, LocalDateTime.class), rs.getObject(6, Integer.class), rs.getString(7));
    }
}
