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
 * Mensajes del Chat de Grupos (tabla mensajes_grupo). Se conservan siempre;
 * solo se borran cuando se elimina el grupo (ON DELETE CASCADE).
 */
public class MensajeGrupoDAO {

    private final BaseDatos bd;

    public MensajeGrupoDAO(BaseDatos bd) {
        this.bd = bd;
    }

    /** Guarda un mensaje y lo regresa con su id y la fecha que puso MySQL. */
    public MensajeGuardado guardar(int grupoId, String remitente, String texto) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO mensajes_grupo (grupo_id, remitente, texto) VALUES (?, ?, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, grupoId);
            ps.setString(2, remitente);
            ps.setString(3, texto);
            ps.executeUpdate();
            long id;
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                id = rs.getLong(1);
            }
            try (PreparedStatement q = con.prepareStatement("SELECT fecha FROM mensajes_grupo WHERE id = ?")) {
                q.setLong(1, id);
                try (ResultSet rs = q.executeQuery()) {
                    rs.next();
                    return new MensajeGuardado(id, remitente, String.valueOf(grupoId), texto,
                            rs.getObject(1, LocalDateTime.class));
                }
            }
        }
    }

    /** Ultimos {@code limite} mensajes del grupo, del mas viejo al mas nuevo. */
    public List<MensajeGuardado> historial(int grupoId, int limite) throws SQLException {
        String sql = "SELECT id, remitente, texto, fecha FROM mensajes_grupo WHERE grupo_id = ?"
                + " ORDER BY fecha DESC, id DESC LIMIT ?";
        List<MensajeGuardado> lista = new ArrayList<>();
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, grupoId);
            ps.setInt(2, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new MensajeGuardado(rs.getLong("id"), rs.getString("remitente"),
                            String.valueOf(grupoId), rs.getString("texto"), rs.getObject("fecha", LocalDateTime.class)));
                }
            }
        }
        Collections.reverse(lista);
        return lista;
    }
}
