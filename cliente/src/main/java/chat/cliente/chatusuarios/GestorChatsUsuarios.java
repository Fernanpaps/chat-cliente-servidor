package chat.cliente.chatusuarios;

import chat.cliente.red.ConexionServidor;
import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Lleva las ventanas de Chat de Usuarios abiertas: una por usuario. Si llega
 * un mensaje de alguien y su ventana esta cerrada, la abre sola.
 *
 * Se crea al entrar (junto con la ventana principal) y se cierra con
 * {@link #cerrarTodo()} al cerrar sesion.
 */
public class GestorChatsUsuarios {

    private final ConexionServidor conexion;
    private final Map<String, VentanaChatUsuario> abiertas = new HashMap<>();
    private final List<Runnable> limpieza = new ArrayList<>();
    private Consumer<String> avisos = t -> { };

    public GestorChatsUsuarios(ConexionServidor conexion) {
        this.conexion = conexion;
        escuchar(TipoMensaje.MENSAJE_USUARIO, this::recibir);
        escuchar(TipoMensaje.USUARIO_ELIMINADO, m -> {
            VentanaChatUsuario v = abiertas.get(m.get("usuario"));
            if (v != null) {
                v.otroSeDesconecto();
            }
        });
        escuchar(TipoMensaje.USUARIO_DESCONECTADO, m -> {
            VentanaChatUsuario v = abiertas.get(m.get("usuario"));
            if (v != null) {
                v.otroSeDesconecto();
            }
        });
        escuchar(TipoMensaje.USUARIO_CONECTADO, m -> {
            VentanaChatUsuario v = abiertas.get(m.get("usuario"));
            if (v != null) {
                v.otroSeConecto();
            }
        });
    }

    /** Donde mostrar avisos ("Mensaje de beto"). */
    public void setAvisos(Consumer<String> avisos) {
        this.avisos = avisos;
    }

    /** Abre (o trae al frente) la ventana de chat con ese usuario. */
    public VentanaChatUsuario abrir(String usuario) {
        return abrir(usuario, true);
    }

    private VentanaChatUsuario abrir(String usuario, boolean enfocar) {
        VentanaChatUsuario v = abiertas.get(usuario);
        if (v == null) {
            VentanaChatUsuario nueva = new VentanaChatUsuario(conexion, usuario);
            nueva.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent e) {
                    abiertas.remove(usuario, nueva);
                }
            });
            abiertas.put(usuario, nueva);
            nueva.setAutoRequestFocus(enfocar);
            nueva.setVisible(true);
            nueva.cargarHistorial();
            return nueva;
        }
        if (enfocar) {
            v.setState(java.awt.Frame.NORMAL);
            v.toFront();
        }
        return v;
    }

    private void recibir(Mensaje m) {
        VentanaChatUsuario v = abiertas.get(m.getRemitente());
        if (v != null) {
            v.recibir(m);
        } else {
            // La ventana estaba cerrada: se abre y el historial ya incluye este mensaje.
            abrir(m.getRemitente(), false);
            String t = m.get("texto");
            avisos.accept("Mensaje de " + m.getRemitente() + ": " + (t.length() > 40 ? t.substring(0, 40) + "…" : t));
        }
    }

    /** Ventana abierta con ese usuario, o null. */
    public VentanaChatUsuario ventana(String usuario) {
        return abiertas.get(usuario);
    }

    /** Cierra todas las ventanas de chat y deja de escuchar al servidor (al cerrar sesion). */
    public void cerrarTodo() {
        limpieza.forEach(Runnable::run);
        limpieza.clear();
        new ArrayList<>(abiertas.values()).forEach(VentanaChatUsuario::dispose);
        abiertas.clear();
    }

    private void escuchar(TipoMensaje tipo, Consumer<Mensaje> oyente) {
        conexion.alRecibir(tipo, oyente);
        limpieza.add(() -> conexion.quitarOyente(tipo, oyente));
    }
}
