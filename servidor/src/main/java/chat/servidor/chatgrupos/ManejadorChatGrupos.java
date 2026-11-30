package chat.servidor.chatgrupos;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import chat.servidor.bd.Grupo;
import chat.servidor.bd.GrupoDAO;
import chat.servidor.bd.MensajeGrupoDAO;
import chat.servidor.bd.MensajeGuardado;
import chat.servidor.log.Bitacora;
import chat.servidor.red.ConexionCliente;
import chat.servidor.red.Conexiones;
import chat.servidor.red.Servidor;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Chat de Grupos. Los mensajes se guardan SIEMPRE en la BD; quien entra
 * despues al grupo puede leer todo el historial. Solo los miembros (no los
 * invitados pendientes) leen y escriben. El dueno puede escribir aunque
 * todavia nadie haya aceptado.
 *
 * <h2>Protocolo</h2>
 * <ul>
 * <li><b>MENSAJE_GRUPO</b> {grupo, texto} → OK {fecha} | ERROR. Los demas miembros
 *     conectados reciben MENSAJE_GRUPO {grupo, nombre, remitente, texto, fecha}.</li>
 * <li><b>HISTORIAL_GRUPO</b> {grupo} → OK {grupo, nombre, miembros} con todos los
 *     mensajes en {@link Mensaje#getMensajes()}.</li>
 * </ul>
 */
public class ManejadorChatGrupos {

    public static final int MAX_TEXTO = 2000;
    private static final int MAX_HISTORIAL = 2000;

    private final GrupoDAO grupos;
    private final MensajeGrupoDAO mensajes;
    private Conexiones conexiones;

    public ManejadorChatGrupos(GrupoDAO grupos, MensajeGrupoDAO mensajes) {
        this.grupos = grupos;
        this.mensajes = mensajes;
    }

    public void registrarEn(Servidor servidor) {
        conexiones = servidor.getConexiones();
        servidor.getEnrutador().registrar(TipoMensaje.MENSAJE_GRUPO, this::mensaje);
        servidor.getEnrutador().registrar(TipoMensaje.HISTORIAL_GRUPO, this::historial);
    }

    void mensaje(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        String texto = m.get("texto");
        if (texto == null || texto.isBlank()) {
            conexion.responderError(m, "El mensaje está vacío");
            return;
        }
        if (texto.length() > MAX_TEXTO) {
            conexion.responderError(m, "El mensaje es muy largo (máximo " + MAX_TEXTO + " caracteres)");
            return;
        }
        Optional<Grupo> g = grupoDelMiembro(conexion, m);
        if (g.isEmpty()) {
            return;
        }
        MensajeGuardado guardado = mensajes.guardar(g.get().id(), yo, texto);
        Mensaje aviso = aMensaje(guardado, g.get());
        int entregados = 0;
        for (String miembro : grupos.miembros(g.get().id())) {
            if (!miembro.equals(yo) && conexiones.enviarA(miembro, aviso)) {
                entregados++;
            }
        }
        Bitacora.registrar("CHAT_GRUPOS", yo, "En '" + g.get().nombre() + "': " + texto
                + " (entregado a " + entregados + " conectado(s))");
        conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK).put("fecha", guardado.fecha().toString()));
    }

    void historial(ConexionCliente conexion, Mensaje m) throws SQLException {
        Optional<Grupo> g = grupoDelMiembro(conexion, m);
        if (g.isEmpty()) {
            return;
        }
        List<String> miembros = grupos.miembros(g.get().id());
        Mensaje r = ConexionCliente.respuesta(m, TipoMensaje.OK)
                .put("grupo", String.valueOf(g.get().id()))
                .put("nombre", g.get().nombre())
                .put("dueno", g.get().dueno())
                .putLista("miembros", miembros);
        for (MensajeGuardado guardado : mensajes.historial(g.get().id(), MAX_HISTORIAL)) {
            r.agregarMensaje(aMensaje(guardado, g.get()));
        }
        conexion.enviar(r);
    }

    private Optional<Grupo> grupoDelMiembro(ConexionCliente conexion, Mensaje m) throws SQLException {
        Optional<Grupo> g = Optional.empty();
        try {
            g = grupos.buscar(Integer.parseInt(m.get("grupo")));
        } catch (NumberFormatException | NullPointerException e) {
            // se responde abajo
        }
        if (g.isEmpty()) {
            conexion.responderError(m, "Ese grupo ya no existe");
            return Optional.empty();
        }
        if (!grupos.esMiembro(g.get().id(), conexion.getUsuario())) {
            conexion.responderError(m, "No eres miembro de ese grupo"
                    + (grupos.tieneInvitacionPendiente(g.get().id(), conexion.getUsuario())
                    ? ": primero acepta la invitación" : ""));
            return Optional.empty();
        }
        return g;
    }

    private static Mensaje aMensaje(MensajeGuardado guardado, Grupo g) {
        return new Mensaje(TipoMensaje.MENSAJE_GRUPO)
                .setRemitente(guardado.remitente())
                .put("grupo", String.valueOf(g.id()))
                .put("nombre", g.nombre())
                .put("texto", guardado.texto())
                .setFecha(guardado.fecha());
    }
}
