package chat.servidor.amistades;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import chat.servidor.bd.AmistadDAO;
import chat.servidor.bd.Invitacion;
import chat.servidor.bd.MensajeAmigoDAO;
import chat.servidor.bd.Usuario;
import chat.servidor.bd.UsuarioDAO;
import chat.servidor.log.Bitacora;
import chat.servidor.red.ConexionCliente;
import chat.servidor.red.Conexiones;
import chat.servidor.red.Servidor;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Amistades e invitaciones. Todo se guarda en la BD: si el invitado esta
 * desconectado, recibe la invitacion al volver a entrar (aunque el servidor
 * se haya reiniciado), porque su cliente pide LISTA_AMIGOS al iniciar sesion.
 *
 * <h2>Protocolo (peticiones del cliente)</h2>
 * <ul>
 * <li><b>INVITACION_AMISTAD</b> {usuario} → OK {usuario, id} | ERROR</li>
 * <li><b>RESPUESTA_AMISTAD</b> {id, aceptar=true|false} → OK {usuario, aceptada} | ERROR</li>
 * <li><b>ELIMINAR_AMIGO</b> {usuario} → OK | ERROR. Tambien borra la conversacion
 *     del Chat de Amigos entre los dos.</li>
 * <li><b>LISTA_AMIGOS</b> {} → OK {conectados, desconectados, enviadas} y en
 *     {@link Mensaje#getMensajes()} las invitaciones recibidas pendientes
 *     (cada una INVITACION_AMISTAD con remitente, id y fecha).</li>
 * </ul>
 * <h2>Avisos que manda el servidor (si el otro esta conectado)</h2>
 * <ul>
 * <li><b>INVITACION_AMISTAD</b> {remitente, id} al invitado.</li>
 * <li><b>RESPUESTA_AMISTAD</b> {usuario, aceptada} a quien invito.</li>
 * <li><b>ELIMINAR_AMIGO</b> {usuario} al amigo eliminado.</li>
 * </ul>
 */
public class ManejadorAmistades {

    private final UsuarioDAO usuarios;
    private final AmistadDAO amistades;
    private final MensajeAmigoDAO mensajesAmigos;
    private Conexiones conexiones;

    public ManejadorAmistades(UsuarioDAO usuarios, AmistadDAO amistades, MensajeAmigoDAO mensajesAmigos) {
        this.usuarios = usuarios;
        this.amistades = amistades;
        this.mensajesAmigos = mensajesAmigos;
    }

    public void registrarEn(Servidor servidor) {
        conexiones = servidor.getConexiones();
        servidor.getEnrutador().registrar(TipoMensaje.INVITACION_AMISTAD, this::invitar);
        servidor.getEnrutador().registrar(TipoMensaje.RESPUESTA_AMISTAD, this::responder);
        servidor.getEnrutador().registrar(TipoMensaje.ELIMINAR_AMIGO, this::eliminar);
        servidor.getEnrutador().registrar(TipoMensaje.LISTA_AMIGOS, this::lista);
    }

    void invitar(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        String escrito = m.get("usuario") == null ? "" : m.get("usuario").trim();
        if (escrito.isEmpty()) {
            conexion.responderError(m, "Escribe a quién quieres invitar");
            return;
        }
        Optional<Usuario> cuenta = usuarios.buscar(escrito);
        if (cuenta.isEmpty()) {
            conexion.responderError(m, "El usuario " + escrito + " no existe");
            return;
        }
        String otro = cuenta.get().usuario();
        if (otro.equals(yo)) {
            conexion.responderError(m, "No puedes invitarte a ti mismo");
            return;
        }
        if (amistades.sonAmigos(yo, otro)) {
            conexion.responderError(m, otro + " ya es tu amigo");
            return;
        }
        Optional<Invitacion> pendiente = amistades.invitacionPendiente(yo, otro);
        if (pendiente.isPresent()) {
            conexion.responderError(m, pendiente.get().remitente().equals(yo)
                    ? "Ya le mandaste una invitación a " + otro + "; falta que responda"
                    : otro + " ya te mandó una invitación: acéptala en Invitaciones recibidas");
            return;
        }

        Invitacion inv = amistades.crearInvitacion(yo, otro);
        boolean enLinea = conexiones.enviarA(otro, aviso(inv));
        Bitacora.registrar("AMISTADES", yo, "Invitó a " + otro + " (invitación " + inv.id() + ", "
                + (enLinea ? "entregada al momento" : "guardada hasta que se conecte") + ")");
        conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK)
                .put("usuario", otro).put("id", String.valueOf(inv.id())));
    }

    void responder(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        int id;
        try {
            id = Integer.parseInt(m.get("id"));
        } catch (NumberFormatException | NullPointerException e) {
            conexion.responderError(m, "Invitación no válida");
            return;
        }
        boolean aceptar = Boolean.parseBoolean(m.get("aceptar"));
        Optional<Invitacion> inv = amistades.buscarInvitacion(id);
        if (inv.isEmpty() || !inv.get().destinatario().equals(yo)) {
            conexion.responderError(m, "Esa invitación no existe");
            return;
        }
        if (!amistades.responder(id, aceptar)) {
            conexion.responderError(m, "Esa invitación ya fue respondida");
            return;
        }
        String quienInvito = inv.get().remitente();
        Bitacora.registrar("AMISTADES", yo, (aceptar ? "Aceptó" : "Rechazó") + " la invitación de " + quienInvito);
        conexiones.enviarA(quienInvito, new Mensaje(TipoMensaje.RESPUESTA_AMISTAD)
                .put("usuario", yo).put("aceptada", String.valueOf(aceptar)));
        conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK)
                .put("usuario", quienInvito).put("aceptada", String.valueOf(aceptar)));
    }

    void eliminar(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        String otro = m.get("usuario");
        if (otro == null || otro.isBlank()) {
            conexion.responderError(m, "Falta el usuario");
            return;
        }
        if (!amistades.eliminarAmistad(yo, otro)) {
            conexion.responderError(m, otro + " no es tu amigo");
            return;
        }
        int borrados = mensajesAmigos.borrarConversacion(yo, otro);
        Bitacora.registrar("AMISTADES", yo, "Eliminó a " + otro + " de sus amigos y se borró su conversación ("
                + borrados + " mensaje(s))");
        conexiones.enviarA(otro, new Mensaje(TipoMensaje.ELIMINAR_AMIGO).put("usuario", yo));
        conexion.responderOk(m);
    }

    void lista(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        Set<String> enLinea = conexiones.usuariosConectados();
        List<String> conectados = new ArrayList<>();
        List<String> desconectados = new ArrayList<>();
        for (String amigo : amistades.amigosDe(yo)) {
            (enLinea.contains(amigo) ? conectados : desconectados).add(amigo);
        }
        List<String> enviadas = new ArrayList<>();
        for (Invitacion inv : amistades.enviadas(yo)) {
            enviadas.add(inv.destinatario());
        }
        Mensaje r = ConexionCliente.respuesta(m, TipoMensaje.OK)
                .putLista("conectados", conectados)
                .putLista("desconectados", desconectados)
                .putLista("enviadas", enviadas);
        List<Invitacion> recibidas = amistades.recibidas(yo);
        for (Invitacion inv : recibidas) {
            r.agregarMensaje(aviso(inv));
        }
        if (!recibidas.isEmpty()) {
            Bitacora.registrar("AMISTADES", yo, "Se le entregaron " + recibidas.size() + " invitación(es) pendiente(s)");
        }
        conexion.enviar(r);
    }

    private static Mensaje aviso(Invitacion inv) {
        return new Mensaje(TipoMensaje.INVITACION_AMISTAD)
                .setRemitente(inv.remitente())
                .setDestinatario(inv.destinatario())
                .put("id", String.valueOf(inv.id()))
                .setFecha(inv.fecha());
    }
}
