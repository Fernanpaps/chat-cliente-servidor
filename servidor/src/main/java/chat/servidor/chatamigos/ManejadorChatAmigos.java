package chat.servidor.chatamigos;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import chat.servidor.bd.AmistadDAO;
import chat.servidor.bd.MensajeAmigoDAO;
import chat.servidor.bd.MensajeGuardado;
import chat.servidor.log.Bitacora;
import chat.servidor.red.ConexionCliente;
import chat.servidor.red.Conexiones;
import chat.servidor.red.Servidor;
import java.sql.SQLException;
import java.util.List;

/**
 * Chat de Amigos: mensajes PERSISTENTES entre amigos, guardados en la BD.
 * Se pueden mandar aunque el amigo este desconectado; los lee al volver.
 * Es independiente del Chat de Usuarios (otra tabla, otros tipos de mensaje).
 *
 * <h2>Protocolo</h2>
 * <ul>
 * <li><b>MENSAJE_AMIGO</b> {destinatario, texto} → OK {fecha} | ERROR. Si el amigo
 *     esta conectado recibe MENSAJE_AMIGO {remitente, destinatario, texto, fecha}.</li>
 * <li><b>HISTORIAL_AMIGO</b> {usuario} → OK con la conversacion en
 *     {@link Mensaje#getMensajes()}; marca como recibidos los mensajes de ese amigo.</li>
 * <li><b>HISTORIAL_AMIGO</b> {} (sin usuario) → OK con los mensajes que te mandaron
 *     mientras estabas desconectado y aun no abres. El cliente lo pide al entrar.</li>
 * </ul>
 */
public class ManejadorChatAmigos {

    public static final int MAX_TEXTO = 2000;
    private static final int MAX_HISTORIAL = 500;

    private final AmistadDAO amistades;
    private final MensajeAmigoDAO mensajes;
    private Conexiones conexiones;

    public ManejadorChatAmigos(AmistadDAO amistades, MensajeAmigoDAO mensajes) {
        this.amistades = amistades;
        this.mensajes = mensajes;
    }

    public void registrarEn(Servidor servidor) {
        conexiones = servidor.getConexiones();
        servidor.getEnrutador().registrar(TipoMensaje.MENSAJE_AMIGO, this::mensaje);
        servidor.getEnrutador().registrar(TipoMensaje.HISTORIAL_AMIGO, this::historial);
    }

    void mensaje(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        String amigo = m.getDestinatario();
        String texto = m.get("texto");
        if (amigo == null || amigo.isBlank()) {
            conexion.responderError(m, "Falta el destinatario");
            return;
        }
        if (texto == null || texto.isBlank()) {
            conexion.responderError(m, "El mensaje está vacío");
            return;
        }
        if (texto.length() > MAX_TEXTO) {
            conexion.responderError(m, "El mensaje es muy largo (máximo " + MAX_TEXTO + " caracteres)");
            return;
        }
        if (!amistades.sonAmigos(yo, amigo)) {
            conexion.responderError(m, amigo + " no es tu amigo");
            return;
        }

        boolean enLinea = conexiones.estaConectado(amigo);
        MensajeGuardado g = mensajes.guardar(yo, amigo, texto, enLinea);
        boolean entregado = enLinea && conexiones.enviarA(amigo, aMensaje(g));
        if (enLinea && !entregado) {
            mensajes.marcarPendiente(g.id());
        }
        Bitacora.registrar("CHAT_AMIGOS", yo, "→ " + amigo + ": " + texto + " ("
                + (entregado ? "entregado" : "guardado hasta que se conecte") + ")");
        conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK).put("fecha", g.fecha().toString()));
    }

    void historial(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        String amigo = m.get("usuario");
        Mensaje r = ConexionCliente.respuesta(m, TipoMensaje.OK);

        if (amigo == null || amigo.isBlank()) {
            List<MensajeGuardado> pendientes = mensajes.noEntregados(yo);
            pendientes.forEach(g -> r.agregarMensaje(aMensaje(g)));
            if (!pendientes.isEmpty()) {
                Bitacora.registrar("CHAT_AMIGOS", yo, "Tiene " + pendientes.size() + " mensaje(s) de amigos sin leer");
            }
            conexion.enviar(r);
            return;
        }

        if (!amistades.sonAmigos(yo, amigo)) {
            conexion.responderError(m, amigo + " no es tu amigo");
            return;
        }
        for (MensajeGuardado g : mensajes.historial(yo, amigo, MAX_HISTORIAL)) {
            r.agregarMensaje(aMensaje(g));
        }
        int leidos = mensajes.marcarEntregados(amigo, yo);
        if (leidos > 0) {
            Bitacora.registrar("CHAT_AMIGOS", yo, "Leyó " + leidos + " mensaje(s) de " + amigo);
        }
        conexion.enviar(r.put("usuario", amigo));
    }

    /**
     * Manda una invitacion a un grupo como mensaje del chat de amigos (la
     * instruccion pide que la invitacion llegue por ahi). El cliente la muestra
     * con botones Aceptar / Rechazar.
     */
    public void enviarInvitacionGrupo(String de, String para, int idInvitacion, String nombreGrupo)
            throws SQLException {
        boolean enLinea = conexiones.estaConectado(para);
        MensajeGuardado g = mensajes.guardar(de, para, "Te invito al grupo '" + nombreGrupo + "'", enLinea,
                idInvitacion);
        if (enLinea && !conexiones.enviarA(para, aMensaje(g))) {
            mensajes.marcarPendiente(g.id());
        }
        Bitacora.registrar("CHAT_AMIGOS", de, "→ " + para + ": invitación al grupo '" + nombreGrupo + "'");
    }

    private static Mensaje aMensaje(MensajeGuardado g) {
        Mensaje m = new Mensaje(TipoMensaje.MENSAJE_AMIGO)
                .setRemitente(g.remitente())
                .setDestinatario(g.destino())
                .put("texto", g.texto())
                .put("id", String.valueOf(g.id()))
                .setFecha(g.fecha());
        if (g.invitacionGrupo() != null) {
            m.put("invitacionGrupo", String.valueOf(g.invitacionGrupo()));
            m.put("invitacionEstado", g.estadoInvitacion() == null ? "ELIMINADA" : g.estadoInvitacion());
        }
        return m;
    }
}
