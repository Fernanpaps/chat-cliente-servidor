package chat.cliente.red;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.format.DateTimeFormatter;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.WindowConstants;

/**
 * Ventana TEMPORAL para probar la conexion (partes 1 y 2) mientras no
 * existen las ventanas de verdad. Permite entrar con el login de prueba,
 * mandar un mensaje a otro usuario y ver todo lo que llega del servidor.
 *
 * Cuando exista la ventana de login (integrante 4), ClienteMain abre esa
 * en lugar de esta y este archivo se puede borrar.
 */
public class VentanaPruebaRed extends JFrame {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final ConexionServidor conexion;
    private final JTextField campoUsuario = new JTextField(12);
    private final JButton botonEntrar = new JButton("Entrar");
    private final JTextField campoDestino = new JTextField(10);
    private final JTextField campoTexto = new JTextField(25);
    private final JButton botonEnviar = new JButton("Enviar");
    private final JTextArea areaMensajes = new JTextArea(18, 50);
    private final JLabel estado = new JLabel();

    public VentanaPruebaRed(ConexionServidor conexion) {
        super("Prueba de conexion");
        this.conexion = conexion;
        armarVentana();

        botonEntrar.addActionListener(e -> entrar());
        campoUsuario.addActionListener(e -> entrar());
        botonEnviar.addActionListener(e -> enviar());
        campoTexto.addActionListener(e -> enviar());

        conexion.alRecibirCualquiera(this::mostrar);
        conexion.alDesconectarse(() -> {
            estado.setText("Se perdio la conexion con el servidor");
            botonEntrar.setEnabled(false);
            botonEnviar.setEnabled(false);
        });
    }

    private void armarVentana() {
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        areaMensajes.setEditable(false);
        areaMensajes.setLineWrap(true);

        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT));
        arriba.add(new JLabel("Usuario:"));
        arriba.add(campoUsuario);
        arriba.add(botonEntrar);

        JPanel abajo = new JPanel(new FlowLayout(FlowLayout.LEFT));
        abajo.add(new JLabel("Para:"));
        abajo.add(campoDestino);
        abajo.add(campoTexto);
        abajo.add(botonEnviar);
        botonEnviar.setEnabled(false);

        JPanel sur = new JPanel(new GridLayout(2, 1));
        sur.add(abajo);
        sur.add(estado);
        estado.setBorder(BorderFactory.createEmptyBorder(0, 8, 4, 8));
        estado.setText("Conectado a " + conexion.getServidor() + ". Escribe un usuario y dale Entrar.");

        getContentPane().add(arriba, BorderLayout.NORTH);
        getContentPane().add(new JScrollPane(areaMensajes), BorderLayout.CENTER);
        getContentPane().add(sur, BorderLayout.SOUTH);
        pack();
        setLocationByPlatform(true);
    }

    private void entrar() {
        String usuario = campoUsuario.getText().trim();
        if (usuario.isEmpty()) {
            return;
        }
        botonEntrar.setEnabled(false);
        conexion.peticion(new Mensaje(TipoMensaje.LOGIN).put("usuario", usuario), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                conexion.setUsuario(usuario);
                setTitle("Prueba de conexion - " + usuario);
                campoUsuario.setEditable(false);
                botonEnviar.setEnabled(true);
                estado.setText("Sesion iniciada como " + usuario);
            } else {
                botonEntrar.setEnabled(true);
                estado.setText("No se pudo entrar: " + r.get("texto"));
            }
        });
    }

    private void enviar() {
        String destino = campoDestino.getText().trim();
        String texto = campoTexto.getText().trim();
        if (destino.isEmpty() || texto.isEmpty()) {
            return;
        }
        conexion.enviar(new Mensaje(TipoMensaje.MENSAJE_USUARIO).setDestinatario(destino).put("texto", texto));
        areaMensajes.append("[" + HORA.format(java.time.LocalTime.now()) + "] yo -> " + destino + ": " + texto + "\n");
        campoTexto.setText("");
    }

    private void mostrar(Mensaje m) {
        String linea;
        if (m.getTipo() == TipoMensaje.MENSAJE_USUARIO) {
            linea = m.getRemitente() + ": " + m.get("texto");
        } else if (m.getTipo() == TipoMensaje.ERROR) {
            linea = "ERROR (" + m.get("respuestaA") + "): " + m.get("texto");
        } else {
            linea = m.toString();
        }
        areaMensajes.append("[" + m.getFecha().format(HORA) + "] " + linea + "\n");
    }
}
