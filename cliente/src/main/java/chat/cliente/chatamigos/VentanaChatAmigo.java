package chat.cliente.chatamigos;

import chat.cliente.red.ConexionServidor;
import chat.cliente.ui.PanelConversacion;
import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.BorderLayout;
import java.awt.Color;
import java.time.LocalDateTime;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.WindowConstants;

/**
 * Ventana de chat con un amigo (Chat de Amigos). El historial se guarda en la
 * BD del servidor, asi que se puede escribir aunque el amigo este
 * desconectado: lo leera al volver a entrar.
 */
public class VentanaChatAmigo extends JFrame {

    private static final Color VERDE = new Color(0x2E7D32);
    private static final Color GRIS = new Color(0x757575);

    private final ConexionServidor conexion;
    private final String amigo;
    private final PanelConversacion panel;
    private final JLabel estado = new JLabel();

    VentanaChatAmigo(ConexionServidor conexion, String amigo, boolean conectado) {
        super("Amigo: " + amigo);
        this.conexion = conexion;
        this.amigo = amigo;
        this.panel = new PanelConversacion(conexion.getUsuario());

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        estado.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        getContentPane().add(estado, BorderLayout.NORTH);
        getContentPane().add(panel, BorderLayout.CENTER);
        setSize(420, 480);
        setLocationByPlatform(true);

        panel.setAlEnviar(this::enviar);
        marcarConectado(conectado);
    }

    /** Carga el historial guardado (y le avisa al servidor que ya se leyo). */
    void cargarHistorial() {
        conexion.peticion(new Mensaje(TipoMensaje.HISTORIAL_AMIGO).put("usuario", amigo), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                panel.ponerMensajes(r.getMensajes());
                if (r.getMensajes().isEmpty()) {
                    panel.agregarAviso("Chat de amigos: los mensajes se guardan aunque " + amigo + " no esté conectado");
                }
            } else {
                panel.agregarError(r.get("texto"));
                panel.setActivo(false);
            }
        });
    }

    private void enviar(String texto) {
        conexion.peticion(new Mensaje(TipoMensaje.MENSAJE_AMIGO).setDestinatario(amigo).put("texto", texto), r -> {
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

    void marcarConectado(boolean si) {
        estado.setText((si ? "● " : "○ ") + amigo + (si ? " — conectado"
                : " — desconectado (leerá tus mensajes cuando entre)"));
        estado.setForeground(si ? VERDE : GRIS);
    }

    void yaNoEsAmigo() {
        panel.agregarAviso(amigo + " ya no es tu amigo");
        panel.setActivo(false);
    }

    public String getAmigo() {
        return amigo;
    }

    /** El panel de la conversacion (para pruebas). */
    public PanelConversacion getPanel() {
        return panel;
    }
}
