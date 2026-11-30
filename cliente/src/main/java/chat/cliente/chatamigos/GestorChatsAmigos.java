package chat.cliente.chatamigos;

import chat.cliente.amistades.GestorAmistades;
import chat.cliente.grupos.GestorGrupos;
import chat.cliente.red.ConexionServidor;
import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.Frame;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Ventanas del Chat de Amigos abiertas (una por amigo).
 *
 * Al entrar pide los mensajes que le mandaron mientras estaba desconectado y
 * abre la ventana de cada amigo que le escribio. Si llega un mensaje con la
 * ventana cerrada, la abre sola.
 */
public class GestorChatsAmigos {

    private final ConexionServidor conexion;
    private final GestorAmistades amistades;
    private final Map<String, VentanaChatAmigo> abiertas = new HashMap<>();
    private final List<Runnable> limpieza = new ArrayList<>();
    private Consumer<String> avisos = t -> { };
    private GestorGrupos grupos;

    public GestorChatsAmigos(ConexionServidor conexion, GestorAmistades amistades) {
        this.conexion = conexion;
        this.amistades = amistades;
        escuchar(TipoMensaje.MENSAJE_AMIGO, this::recibir);
        escuchar(TipoMensaje.USUARIO_CONECTADO, m -> presencia(m.get("usuario"), true));
        escuchar(TipoMensaje.USUARIO_DESCONECTADO, m -> presencia(m.get("usuario"), false));
        // Al terminar la amistad (por cualquiera de los dos o porque borro su cuenta)
        // la conversacion se borra en el servidor; la ventana tambien la limpia.
        amistades.alTerminarAmistad(u -> {
            VentanaChatAmigo v = abiertas.get(u);
            if (v != null) {
                v.yaNoEsAmigo();
            }
        });
    }

    /** Para mostrar las invitaciones a grupos (que llegan por este chat) con botones Aceptar/Rechazar. */
    public void setGrupos(GestorGrupos grupos) {
        this.grupos = grupos;
    }

    /** Donde mostrar avisos cortos ("Tienes 3 mensajes de amigos"). */
    public void setAvisos(Consumer<String> avisos) {
        this.avisos = avisos;
    }

    /** Pide los mensajes recibidos mientras estaba desconectado y abre esas conversaciones. */
    public void revisarPendientes() {
        conexion.peticion(new Mensaje(TipoMensaje.HISTORIAL_AMIGO), r -> {
            if (r.getTipo() != TipoMensaje.OK || r.getMensajes().isEmpty()) {
                return;
            }
            Set<String> quienes = new LinkedHashSet<>();
            r.getMensajes().forEach(m -> quienes.add(m.getRemitente()));
            avisos.accept("Tienes " + r.getMensajes().size() + " mensaje(s) de amigos mientras no estabas");
            quienes.forEach(u -> abrir(u, false));
        });
    }

    /** Abre (o trae al frente) el chat con ese amigo. */
    public VentanaChatAmigo abrir(String amigo) {
        return abrir(amigo, true);
    }

    private VentanaChatAmigo abrir(String amigo, boolean enfocar) {
        VentanaChatAmigo v = abiertas.get(amigo);
        if (v == null) {
            boolean conectado = amistades.getConectados().contains(amigo);
            VentanaChatAmigo nueva = new VentanaChatAmigo(conexion, amigo, conectado, grupos);
            nueva.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent e) {
                    abiertas.remove(amigo, nueva);
                }
            });
            abiertas.put(amigo, nueva);
            nueva.setAutoRequestFocus(enfocar);
            nueva.setVisible(true);
            nueva.cargarHistorial();
            return nueva;
        }
        if (enfocar) {
            v.setState(Frame.NORMAL);
            v.toFront();
        }
        return v;
    }

    private void recibir(Mensaje m) {
        VentanaChatAmigo v = abiertas.get(m.getRemitente());
        if (v != null) {
            v.recibir(m);
        } else {
            // La ventana estaba cerrada: se abre y el historial ya incluye este mensaje.
            abrir(m.getRemitente(), false);
            if (m.get("invitacionGrupo") == null) {
                avisos.accept("Mensaje de tu amigo " + m.getRemitente() + ": " + recortar(m.get("texto")));
            }
        }
    }

    static String recortar(String texto) {
        return texto == null || texto.length() <= 40 ? texto : texto.substring(0, 40) + "…";
    }

    private void presencia(String usuario, boolean conectado) {
        VentanaChatAmigo v = abiertas.get(usuario);
        if (v != null) {
            v.marcarConectado(conectado);
        }
    }

    /** Ventana abierta con ese amigo, o null. */
    public VentanaChatAmigo ventana(String amigo) {
        return abiertas.get(amigo);
    }

    /** Cierra todas las ventanas y deja de escuchar (al cerrar sesion). */
    public void cerrarTodo() {
        limpieza.forEach(Runnable::run);
        limpieza.clear();
        new ArrayList<>(abiertas.values()).forEach(VentanaChatAmigo::dispose);
        abiertas.clear();
    }

    private void escuchar(TipoMensaje tipo, Consumer<Mensaje> oyente) {
        conexion.alRecibir(tipo, oyente);
        limpieza.add(() -> conexion.quitarOyente(tipo, oyente));
    }
}
