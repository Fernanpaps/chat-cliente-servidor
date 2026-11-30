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
 * Grupos, sus miembros y sus invitaciones (tablas grupos, miembros_grupo e
 * invitaciones_grupo). Las reglas (minimo de 3, dueno...) las aplica el
 * modulo de grupos del servidor; aqui solo se lee y escribe.
 */
public class GrupoDAO {

    private static final String SELECT_INVITACION = "SELECT i.id, i.grupo_id, g.nombre, i.invitado, i.invitado_por,"
            + " i.estado, i.fecha FROM invitaciones_grupo i JOIN grupos g ON g.id = i.grupo_id";

    private final BaseDatos bd;

    public GrupoDAO(BaseDatos bd) {
        this.bd = bd;
    }

    // ------------------------------------------------------------ grupos

    /** Crea el grupo con el dueno como miembro e invitaciones PENDIENTES para los invitados. */
    public int crear(String nombre, String dueno, List<String> invitados) throws SQLException {
        try (Connection con = bd.conectar()) {
            con.setAutoCommit(false);
            try {
                int id;
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO grupos (nombre, dueno) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, nombre);
                    ps.setString(2, dueno);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        id = rs.getInt(1);
                    }
                }
                agregarMiembro(con, id, dueno);
                for (String invitado : invitados) {
                    invitar(con, id, invitado, dueno);
                }
                con.commit();
                return id;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    public Optional<Grupo> buscar(int id) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement("SELECT id, nombre, dueno, creado_en FROM grupos WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(leerGrupo(rs)) : Optional.empty();
            }
        }
    }

    /** Grupos donde el usuario es miembro, en orden alfabetico. */
    public List<Grupo> gruposDe(String usuario) throws SQLException {
        List<Grupo> lista = new ArrayList<>();
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT g.id, g.nombre, g.dueno, g.creado_en FROM grupos g"
                     + " JOIN miembros_grupo m ON m.grupo_id = g.id WHERE m.usuario = ? ORDER BY g.nombre, g.id")) {
            ps.setString(1, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(leerGrupo(rs));
                }
            }
        }
        return lista;
    }

    public void renombrar(int grupoId, String nombre) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement("UPDATE grupos SET nombre = ? WHERE id = ?")) {
            ps.setString(1, nombre);
            ps.setInt(2, grupoId);
            ps.executeUpdate();
        }
    }

    public void cambiarDueno(int grupoId, String nuevoDueno) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement("UPDATE grupos SET dueno = ? WHERE id = ?")) {
            ps.setString(1, nuevoDueno);
            ps.setInt(2, grupoId);
            ps.executeUpdate();
        }
    }

    /** Borra el grupo con sus miembros, invitaciones y mensajes (ON DELETE CASCADE). */
    public void eliminar(int grupoId) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement("DELETE FROM grupos WHERE id = ?")) {
            ps.setInt(1, grupoId);
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------ miembros

    /** Miembros en el orden en que entraron (el primero suele ser el dueno). */
    public List<String> miembros(int grupoId) throws SQLException {
        return nombres("SELECT usuario FROM miembros_grupo WHERE grupo_id = ? ORDER BY desde, usuario", grupoId);
    }

    public boolean esMiembro(int grupoId, String usuario) throws SQLException {
        return existe("SELECT 1 FROM miembros_grupo WHERE grupo_id = ? AND usuario = ?", grupoId, usuario);
    }

    /** @return false si no era miembro */
    public boolean quitarMiembro(int grupoId, String usuario) throws SQLException {
        return actualizar("DELETE FROM miembros_grupo WHERE grupo_id = ? AND usuario = ?", grupoId, usuario) > 0;
    }

    // ------------------------------------------------------------ invitaciones

    public int invitar(int grupoId, String invitado, String invitadoPor) throws SQLException {
        try (Connection con = bd.conectar()) {
            return invitar(con, grupoId, invitado, invitadoPor);
        }
    }

    /** Usuarios con invitacion PENDIENTE a este grupo. */
    public List<String> pendientes(int grupoId) throws SQLException {
        return nombres("SELECT invitado FROM invitaciones_grupo WHERE grupo_id = ? AND estado = 'PENDIENTE'"
                + " ORDER BY fecha, id", grupoId);
    }

    public boolean tieneInvitacionPendiente(int grupoId, String usuario) throws SQLException {
        return existe("SELECT 1 FROM invitaciones_grupo WHERE grupo_id = ? AND invitado = ? AND estado = 'PENDIENTE'",
                grupoId, usuario);
    }

    /** La invitacion PENDIENTE de un usuario a un grupo, si existe. */
    public Optional<InvitacionGrupo> invitacionPendiente(int grupoId, String usuario) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement(SELECT_INVITACION
                     + " WHERE i.grupo_id = ? AND i.invitado = ? AND i.estado = 'PENDIENTE'")) {
            ps.setInt(1, grupoId);
            ps.setString(2, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(leerInvitacion(rs)) : Optional.empty();
            }
        }
    }

    /**
     * Las invitaciones que mando un usuario pasan a nombre del dueno actual de
     * cada grupo (se usa antes de eliminar la cuenta, para que no se borren en cascada).
     */
    public void reasignarInvitaciones(String usuario) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement("UPDATE invitaciones_grupo i JOIN grupos g ON g.id = i.grupo_id"
                     + " SET i.invitado_por = g.dueno WHERE i.invitado_por = ? AND g.dueno <> ?")) {
            ps.setString(1, usuario);
            ps.setString(2, usuario);
            ps.executeUpdate();
        }
    }

    /** @return false si no habia invitacion pendiente */
    public boolean cancelarInvitacion(int grupoId, String usuario) throws SQLException {
        return actualizar("DELETE FROM invitaciones_grupo WHERE grupo_id = ? AND invitado = ? AND estado = 'PENDIENTE'",
                grupoId, usuario) > 0;
    }

    public Optional<InvitacionGrupo> buscarInvitacion(int id) throws SQLException {
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement(SELECT_INVITACION + " WHERE i.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(leerInvitacion(rs)) : Optional.empty();
            }
        }
    }

    /** Invitaciones PENDIENTES que tiene este usuario. */
    public List<InvitacionGrupo> invitacionesDe(String usuario) throws SQLException {
        List<InvitacionGrupo> lista = new ArrayList<>();
        try (Connection con = bd.conectar();
             PreparedStatement ps = con.prepareStatement(SELECT_INVITACION
                     + " WHERE i.invitado = ? AND i.estado = 'PENDIENTE' ORDER BY i.fecha, i.id")) {
            ps.setString(1, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(leerInvitacion(rs));
                }
            }
        }
        return lista;
    }

    /**
     * Acepta (entra como miembro) o rechaza una invitacion PENDIENTE.
     *
     * @return false si ya no estaba pendiente
     */
    public boolean responderInvitacion(int id, boolean aceptar) throws SQLException {
        try (Connection con = bd.conectar()) {
            con.setAutoCommit(false);
            try {
                InvitacionGrupo inv;
                try (PreparedStatement ps = con.prepareStatement(SELECT_INVITACION + " WHERE i.id = ? FOR UPDATE")) {
                    ps.setInt(1, id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            con.rollback();
                            return false;
                        }
                        inv = leerInvitacion(rs);
                    }
                }
                if (!inv.pendiente()) {
                    con.rollback();
                    return false;
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE invitaciones_grupo SET estado = ?, fecha_respuesta = NOW() WHERE id = ?")) {
                    ps.setString(1, aceptar ? "ACEPTADA" : "RECHAZADA");
                    ps.setInt(2, id);
                    ps.executeUpdate();
                }
                if (aceptar) {
                    agregarMiembro(con, inv.grupoId(), inv.invitado());
                }
                con.commit();
                return true;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    /** Integrantes que cuentan para el minimo: miembros + invitaciones pendientes. */
    public int conteo(int grupoId) throws SQLException {
        return miembros(grupoId).size() + pendientes(grupoId).size();
    }

    // ------------------------------------------------------------ utilidades

    private static void agregarMiembro(Connection con, int grupoId, String usuario) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT IGNORE INTO miembros_grupo (grupo_id, usuario) VALUES (?, ?)")) {
            ps.setInt(1, grupoId);
            ps.setString(2, usuario);
            ps.executeUpdate();
        }
    }

    private static int invitar(Connection con, int grupoId, String invitado, String por) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO invitaciones_grupo (grupo_id, invitado, invitado_por) VALUES (?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, grupoId);
            ps.setString(2, invitado);
            ps.setString(3, por);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private List<String> nombres(String sql, int grupoId) throws SQLException {
        List<String> lista = new ArrayList<>();
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, grupoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(rs.getString(1));
                }
            }
        }
        return lista;
    }

    private boolean existe(String sql, int grupoId, String usuario) throws SQLException {
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, grupoId);
            ps.setString(2, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private int actualizar(String sql, int grupoId, String usuario) throws SQLException {
        try (Connection con = bd.conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, grupoId);
            ps.setString(2, usuario);
            return ps.executeUpdate();
        }
    }

    private static Grupo leerGrupo(ResultSet rs) throws SQLException {
        return new Grupo(rs.getInt("id"), rs.getString("nombre"), rs.getString("dueno"),
                rs.getObject("creado_en", LocalDateTime.class));
    }

    private static InvitacionGrupo leerInvitacion(ResultSet rs) throws SQLException {
        return new InvitacionGrupo(rs.getInt(1), rs.getInt(2), rs.getString(3), rs.getString(4), rs.getString(5),
                rs.getString(6), rs.getObject(7, LocalDateTime.class));
    }
}
