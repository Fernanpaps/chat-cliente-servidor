package chat.cliente.chatusuarios;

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
 * Ventana de chat con un usuario conectado (Chat de Usuarios, temporal).
 * Al cerrarla y volverla a abrir se carga la conversacion desde el servidor;
 * cuando cualquiera de los dos se desconecta, la conversacion se borra.
 */
public class VentanaChatUsuario extends JFrame {

    private static final Color VERDE = new Color(0x2E7D32);
    private static final Color GRIS = new Color(0x757575);

    private final ConexionServidor conexion;
    private final String otro;
    private final PanelConversacion panel;
    private final JLabel estado = new JLabel();

    VentanaChatUsuario(ConexionServidor conexion, String otro) {
        super("Chat con " + otro);
        this.conexion = conexion;
        this.otro = otro;
        this.panel = new PanelConversacion(conexion.getUsuario());

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        estado.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        getContentPane().add(estado, BorderLayout.NORTH);
        getContentPane().add(panel, BorderLayout.CENTER);
        setSize(420, 460);
        setLocationByPlatform(true);

        panel.setAlEnviar(this::enviar);
        marcarConectado(true);
    }

    /** Pide al servidor la conversacion guardada (temporal) y la muestra. */
    void cargarHistorial() {
        conexion.peticion(new Mensaje(TipoMensaje.HISTORIAL_USUARIO).put("usuario", otro), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                panel.ponerMensajes(r.getMensajes());
                if (r.getMensajes().isEmpty()) {
                    panel.agregarAviso("Chat temporal: se borra cuando alguno de los dos se desconecta");
                }
            } else {
                panel.agregarError(r.get("texto"));
            }
        });
    }

    private void enviar(String texto) {
        conexion.peticion(new Mensaje(TipoMensaje.MENSAJE_USUARIO).setDestinatario(otro).put("texto", texto), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                LocalDateTime fecha = r.get("fecha") != null ? LocalDateTime.parse(r.get("fecha")) : LocalDateTime.now();
                panel.agregar(conexion.getUsuario(), texto, fecha);
            } else {
                panel.agregarError("No se envió \"" + texto + "\": " + r.get("texto"));
            }
        });
    }

    /** Llega un mensaje de este usuario. */
    void recibir(Mensaje m) {
        panel.agregar(m.getRemitente(), m.get("texto"), m.getFecha());
    }

    void otroSeDesconecto() {
        panel.limpiar();
        panel.agregarAviso(otro + " se desconectó. La conversación temporal se borró.");
        marcarConectado(false);
    }

    void otroSeConecto() {
        panel.agregarAviso(otro + " se volvió a conectar");
        marcarConectado(true);
    }

    private void marcarConectado(boolean si) {
        estado.setText((si ? "● " : "○ ") + otro + (si ? " — conectado" : " — desconectado"));
        estado.setForeground(si ? VERDE : GRIS);
        panel.setActivo(si);
    }

    public String getOtro() {
        return otro;
    }

    /** El panel de la conversacion (para pruebas). */
    public PanelConversacion getPanel() {
        return panel;
    }
}
