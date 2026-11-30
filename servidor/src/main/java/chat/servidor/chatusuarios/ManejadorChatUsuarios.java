package chat.servidor.chatusuarios;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import chat.servidor.log.Bitacora;
import chat.servidor.red.ConexionCliente;
import chat.servidor.red.Conexiones;
import chat.servidor.red.Servidor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Chat de Usuarios: conversaciones entre dos usuarios conectados.
 *
 * Es TEMPORAL: el historial vive solo en la memoria del servidor (no en la BD)
 * y se borra en cuanto cualquiera de los dos se desconecta o cierra sesion.
 * No tiene nada que ver con el Chat de Amigos, que si se guarda.
 *
 * <h2>Protocolo</h2>
 * <ul>
 * <li><b>MENSAJE_USUARIO</b> {destinatario, texto} → OK | ERROR. El destinatario
 *     recibe MENSAJE_USUARIO {remitente, destinatario, texto, fecha}.</li>
 * <li><b>HISTORIAL_USUARIO</b> {usuario} → OK con {@link Mensaje#getMensajes()}
 *     = la conversacion con ese usuario, en orden.</li>
 * </ul>
 */
public class ManejadorChatUsuarios {

    public static final int MAX_TEXTO = 2000;
    private static final int MAX_POR_CONVERSACION = 500;

    /** Conversaciones: llave "a|b" (en orden alfabetico) → mensajes. */
    private final Map<String, List<Mensaje>> conversaciones = new HashMap<>();
    private Conexiones conexiones;

    public void registrarEn(Servidor servidor) {
        conexiones = servidor.getConexiones();
        servidor.getEnrutador().registrar(TipoMensaje.MENSAJE_USUARIO, this::mensaje);
        servidor.getEnrutador().registrar(TipoMensaje.HISTORIAL_USUARIO, this::historial);
        servidor.alDesconectarse(this::borrarConversacionesDe);
    }

    void mensaje(ConexionCliente conexion, Mensaje m) {
        String yo = conexion.getUsuario();
        String otro = m.getDestinatario();
        String texto = m.get("texto");
        if (otro == null || otro.isBlank()) {
            conexion.responderError(m, "Falta el destinatario");
            return;
        }
        if (otro.equals(yo)) {
            conexion.responderError(m, "No puedes mandarte mensajes a ti mismo");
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
        if (!conexiones.estaConectado(otro)) {
            conexion.responderError(m, otro + " no está conectado");
            return;
        }

        // Copia hecha en el servidor: la fecha es la del servidor y no viaja el idPeticion.
        Mensaje copia = new Mensaje(TipoMensaje.MENSAJE_USUARIO)
                .setRemitente(yo)
                .setDestinatario(otro)
                .put("texto", texto);
        guardar(yo, otro, copia);
        if (!conexiones.enviarA(otro, copia)) {
            conexion.responderError(m, otro + " no está conectado");
            return;
        }
        Bitacora.registrar("CHAT_USUARIOS", yo, "Mensaje para " + otro + " (" + texto.length() + " caracteres)");
        conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK)
                .put("fecha", copia.getFecha().toString()));
    }

    void historial(ConexionCliente conexion, Mensaje m) {
        String otro = m.get("usuario");
        if (otro == null || otro.isBlank()) {
            conexion.responderError(m, "Falta el usuario");
            return;
        }
        Mensaje respuesta = ConexionCliente.respuesta(m, TipoMensaje.OK).put("usuario", otro);
        synchronized (conversaciones) {
            List<Mensaje> lista = conversaciones.get(llave(conexion.getUsuario(), otro));
            if (lista != null) {
                lista.forEach(respuesta::agregarMensaje);
            }
        }
        conexion.enviar(respuesta);
    }

    private void guardar(String a, String b, Mensaje mensaje) {
        synchronized (conversaciones) {
            List<Mensaje> lista = conversaciones.computeIfAbsent(llave(a, b), k -> new ArrayList<>());
            lista.add(mensaje);
            if (lista.size() > MAX_POR_CONVERSACION) {
                lista.remove(0);
            }
        }
    }

    /** Al desconectarse alguien se borran todas sus conversaciones temporales. */
    private void borrarConversacionesDe(String usuario) {
        int borradas = 0;
        synchronized (conversaciones) {
            Iterator<String> it = conversaciones.keySet().iterator();
            while (it.hasNext()) {
                String[] partes = it.next().split("\\|");
                if (partes[0].equals(usuario) || partes[1].equals(usuario)) {
                    it.remove();
                    borradas++;
                }
            }
        }
        if (borradas > 0) {
            Bitacora.registrar("CHAT_USUARIOS", usuario, "Se borraron " + borradas
                    + " conversación(es) temporal(es) al desconectarse");
        }
    }

    private static String llave(String a, String b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }
}
