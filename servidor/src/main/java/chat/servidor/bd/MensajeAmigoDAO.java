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
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO mensajes_amigos (remitente, destinatario, texto, entregado) VALUES (?, ?, ?, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, remitente);
            ps.setString(2, destinatario);
            ps.setString(3, texto);
            ps.setBoolean(4, entregado);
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
                            rs.getObject(1, LocalDateTime.class));
                }
            }
        }
    }

    /** Ultimos {@code limite} mensajes entre dos amigos, del mas viejo al mas nuevo. */
    public List<MensajeGuardado> historial(String a, String b, int limite) throws SQLException {
        String sql = "SELECT id, remitente, destinatario, texto, fecha FROM mensajes_amigos"
                + " WHERE (remitente = ? AND destinatario = ?) OR (remitente = ? AND destinatario = ?)"
                + " ORDER BY fecha DESC, id DESC LIMIT ?";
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
        String sql = "SELECT id, remitente, destinatario, texto, fecha FROM mensajes_amigos"
                + " WHERE destinatario = ? AND entregado = FALSE ORDER BY fecha, id";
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

    private static MensajeGuardado leer(ResultSet rs) throws SQLException {
        return new MensajeGuardado(rs.getLong("id"), rs.getString("remitente"), rs.getString("destinatario"),
                rs.getString("texto"), rs.getObject("fecha", LocalDateTime.class));
    }
}
