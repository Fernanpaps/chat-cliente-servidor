package chat.cliente.chatgrupos;

import chat.cliente.red.ConexionServidor;
import chat.cliente.ui.PanelConversacion;
import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.BorderLayout;
import java.awt.Color;
import java.time.LocalDateTime;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.WindowConstants;

/**
 * Chat de un grupo. El historial completo se guarda en el servidor: al abrir
 * la ventana (o al entrar despues al grupo) se ven todos los mensajes anteriores.
 */
public class VentanaChatGrupo extends JFrame {

    private static final Color GRIS = new Color(0x616161);

    private final ConexionServidor conexion;
    private final String grupo;
    private final PanelConversacion panel;
    private final JLabel encabezado = new JLabel();
    private String nombre;

    VentanaChatGrupo(ConexionServidor conexion, String grupo, String nombre) {
        super("Grupo: " + nombre);
        this.conexion = conexion;
        this.grupo = grupo;
        this.nombre = nombre;
        this.panel = new PanelConversacion(conexion.getUsuario());

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        encabezado.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        encabezado.setForeground(GRIS);
        getContentPane().add(encabezado, BorderLayout.NORTH);
        getContentPane().add(panel, BorderLayout.CENTER);
        setSize(460, 500);
        setLocationByPlatform(true);
        panel.setAlEnviar(this::enviar);
    }

    void cargarHistorial() {
        conexion.peticion(new Mensaje(TipoMensaje.HISTORIAL_GRUPO).put("grupo", grupo), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                actualizarDatos(r.get("nombre"), r.get("dueno"), r.getLista("miembros"));
                panel.ponerMensajes(r.getMensajes());
                if (r.getMensajes().isEmpty()) {
                    panel.agregarAviso("Aún no hay mensajes. Todo lo que se escriba aquí se guarda,"
                            + " y quien entre después podrá leerlo");
                }
            } else {
                panel.agregarError(r.get("texto"));
                panel.setActivo(false);
            }
        });
    }

    private void enviar(String texto) {
        conexion.peticion(new Mensaje(TipoMensaje.MENSAJE_GRUPO).put("grupo", grupo).put("texto", texto), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                LocalDateTime fecha = r.get("fecha") != null ? LocalDateTime.parse(r.get("fecha")) : LocalDateTime.now();
                panel.agregar(conexion.getUsuario(), texto, fecha);
            } else {
                panel.agregarError("No se envió \"" + texto + "\": " + r.get("texto"));
            }
        });
    }

    void recibir(Mensaje m) {
        panel.agregar(m.getRemitente(), m.get("texto"), m.getFecha());
    }

    /** Nombre, dueno y miembros actuales (al renombrar o cambiar miembros). */
    void actualizarDatos(String nombre, String dueno, List<String> miembros) {
        this.nombre = nombre;
        setTitle("Grupo: " + nombre);
        encabezado.setText("<html><b>" + nombre + "</b> &nbsp;·&nbsp; dueño: " + dueno
                + " &nbsp;·&nbsp; " + miembros.size() + " miembro" + (miembros.size() == 1 ? "" : "s")
                + ": " + String.join(", ", miembros) + "</html>");
    }

    /** El grupo se elimino o me sacaron: ya no se puede escribir. */
    void yaNoDisponible(String motivo) {
        panel.agregarAviso(motivo);
        panel.setActivo(false);
    }

    public String getGrupo() {
        return grupo;
    }

    public String getNombre() {
        return nombre;
    }

    /** El panel de la conversacion (para pruebas). */
    public PanelConversacion getPanel() {
        return panel;
    }
}
