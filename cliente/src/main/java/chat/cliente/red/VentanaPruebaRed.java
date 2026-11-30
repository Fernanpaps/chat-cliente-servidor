package chat.cliente.red;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.WindowConstants;

/**
 * Ventana TEMPORAL que se abre despues del login mientras no existe la
 * ventana principal (lista global, integrante 5). Permite mandar un mensaje
 * a otro usuario conectado, ver lo que llega del servidor y cerrar sesion.
 */
public class VentanaPruebaRed extends JFrame {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final ConexionServidor conexion;
    private final Runnable alCerrarSesion;
    private final JTextField campoDestino = new JTextField(10);
    private final JTextField campoTexto = new JTextField(25);
    private final JButton botonEnviar = new JButton("Enviar");
    private final JButton botonSalir = new JButton("Cerrar sesión");
    private final JTextArea areaMensajes = new JTextArea(18, 50);
    private final JLabel estado = new JLabel();
    private final Consumer<Mensaje> oyente = this::mostrar;

    /** @param alCerrarSesion se llama despues del LOGOUT (normalmente vuelve a abrir el login) */
    public VentanaPruebaRed(ConexionServidor conexion, Runnable alCerrarSesion) {
        super("Chat - " + conexion.getUsuario() + " (ventana de prueba)");
        this.conexion = conexion;
        this.alCerrarSesion = alCerrarSesion;
        armar();

        botonEnviar.addActionListener(e -> enviar());
        campoTexto.addActionListener(e -> enviar());
        botonSalir.addActionListener(e -> cerrarSesion());

        conexion.alRecibirCualquiera(oyente);
        conexion.alDesconectarse(() -> {
            if (isDisplayable()) {
                estado.setText("Se perdió la conexión con el servidor");
                botonEnviar.setEnabled(false);
                botonSalir.setEnabled(false);
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                conexion.quitarOyente(oyente);
            }
        });
    }

    private void armar() {
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        areaMensajes.setEditable(false);
        areaMensajes.setLineWrap(true);

        JPanel arriba = new JPanel(new BorderLayout());
        arriba.add(new JLabel("  Sesión: " + conexion.getUsuario() + "   |   servidor " + conexion.getServidor()),
                BorderLayout.CENTER);
        arriba.add(botonSalir, BorderLayout.EAST);

        JPanel abajo = new JPanel(new FlowLayout(FlowLayout.LEFT));
        abajo.add(new JLabel("Para:"));
        abajo.add(campoDestino);
        abajo.add(campoTexto);
        abajo.add(botonEnviar);

        JPanel sur = new JPanel(new BorderLayout());
        sur.add(abajo, BorderLayout.CENTER);
        sur.add(estado, BorderLayout.SOUTH);

        getContentPane().add(arriba, BorderLayout.NORTH);
        getContentPane().add(new JScrollPane(areaMensajes), BorderLayout.CENTER);
        getContentPane().add(sur, BorderLayout.SOUTH);
        pack();
        setLocationByPlatform(true);
    }

    private void enviar() {
        String destino = campoDestino.getText().trim();
        String texto = campoTexto.getText().trim();
        if (destino.isEmpty() || texto.isEmpty()) {
            return;
        }
        conexion.enviar(new Mensaje(TipoMensaje.MENSAJE_USUARIO).setDestinatario(destino).put("texto", texto));
        areaMensajes.append("[" + HORA.format(LocalTime.now()) + "] yo -> " + destino + ": " + texto + "\n");
        campoTexto.setText("");
    }

    private void cerrarSesion() {
        botonSalir.setEnabled(false);
        conexion.peticion(new Mensaje(TipoMensaje.LOGOUT), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                conexion.setUsuario(null);
                dispose();
                alCerrarSesion.run();
            } else {
                botonSalir.setEnabled(true);
                JOptionPane.showMessageDialog(this, r.get("texto"), "Chat", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private void mostrar(Mensaje m) {
        String linea;
        if (m.getTipo() == TipoMensaje.MENSAJE_USUARIO) {
            linea = m.getRemitente() + ": " + m.get("texto");
        } else if (m.getTipo() == TipoMensaje.ERROR) {
            linea = "ERROR (" + m.get("respuestaA") + "): " + m.get("texto");
        } else if (m.getTipo() == TipoMensaje.OK) {
            return;
        } else {
            linea = m.toString();
        }
        areaMensajes.append("[" + m.getFecha().format(HORA) + "] " + linea + "\n");
    }
}
