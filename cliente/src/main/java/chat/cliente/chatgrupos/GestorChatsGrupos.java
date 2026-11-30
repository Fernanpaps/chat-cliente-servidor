package chat.cliente.chatgrupos;

import chat.cliente.grupos.GestorGrupos;
import chat.cliente.red.ConexionServidor;
import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.Frame;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Ventanas de Chat de Grupos abiertas (una por grupo). Si llega un mensaje
 * de un grupo con la ventana cerrada, la abre sola. Cuando el grupo cambia
 * (nombre, miembros) o desaparece, actualiza o bloquea su ventana.
 */
public class GestorChatsGrupos {

    private final ConexionServidor conexion;
    private final GestorGrupos grupos;
    private final Map<String, VentanaChatGrupo> abiertas = new HashMap<>();
    private final Runnable alCambiarGrupos = this::revisarGrupos;
    private final Consumer<Mensaje> alRecibir = this::recibir;
    private Consumer<String> avisos = t -> { };

    public void setAvisos(Consumer<String> avisos) {
        this.avisos = avisos;
    }

    public GestorChatsGrupos(ConexionServidor conexion, GestorGrupos grupos) {
        this.conexion = conexion;
        this.grupos = grupos;
        conexion.alRecibir(TipoMensaje.MENSAJE_GRUPO, alRecibir);
        grupos.alCambiar(alCambiarGrupos);
    }

    /** Abre (o trae al frente) el chat del grupo. */
    public VentanaChatGrupo abrir(String grupo, String nombre) {
        return abrir(grupo, nombre, true);
    }

    private VentanaChatGrupo abrir(String grupo, String nombre, boolean enfocar) {
        VentanaChatGrupo v = abiertas.get(grupo);
        if (v == null) {
            VentanaChatGrupo nueva = new VentanaChatGrupo(conexion, grupo, nombre);
            nueva.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent e) {
                    abiertas.remove(grupo, nueva);
                }
            });
            abiertas.put(grupo, nueva);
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
        VentanaChatGrupo v = abiertas.get(m.get("grupo"));
        if (v != null) {
            v.recibir(m);
        } else {
            // La ventana estaba cerrada: se abre y el historial ya incluye este mensaje.
            abrir(m.get("grupo"), m.get("nombre"), false);
            avisos.accept("Mensaje en el grupo '" + m.get("nombre") + "' de " + m.getRemitente());
        }
    }

    /** Cuando cambian los grupos: actualiza nombre y miembros, o bloquea si ya no estoy. */
    private void revisarGrupos() {
        for (VentanaChatGrupo v : new ArrayList<>(abiertas.values())) {
            Mensaje g = grupos.grupo(v.getGrupo());
            if (g == null) {
                v.yaNoDisponible("El grupo '" + v.getNombre() + "' ya no existe o ya no eres miembro");
            } else {
                v.actualizarDatos(g.get("nombre"), g.get("dueno"), g.getLista("miembros"));
            }
        }
    }

    /** Ventana abierta de ese grupo, o null. */
    public VentanaChatGrupo ventana(String grupo) {
        return abiertas.get(grupo);
    }

    /** Cierra todas las ventanas y deja de escuchar (al cerrar sesion). */
    public void cerrarTodo() {
        conexion.quitarOyente(TipoMensaje.MENSAJE_GRUPO, alRecibir);
        grupos.quitarOyente(alCambiarGrupos);
        List<VentanaChatGrupo> todas = new ArrayList<>(abiertas.values());
        todas.forEach(VentanaChatGrupo::dispose);
        abiertas.clear();
    }
}
