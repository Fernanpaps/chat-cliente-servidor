package chat.cliente.acceso;

import chat.cliente.red.ConexionServidor;
import chat.comun.Mensaje;
import chat.comun.ReglasCuenta;
import chat.comun.TipoMensaje;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.WindowConstants;

/**
 * Recuperar el acceso: se contesta la pregunta de seguridad y se elige una
 * contrasena nueva. Tambien desbloquea la cuenta.
 */
public class VentanaRecuperar extends JDialog {

    private final ConexionServidor conexion;
    private final Consumer<String> alRecuperar;
    private final JTextField campoUsuario = new JTextField(18);
    private final JButton botonBuscar = new JButton("Ver mi pregunta");
    private final JLabel etiquetaPregunta = new JLabel("-");
    private final JTextField campoRespuesta = new JTextField(18);
    private final JPasswordField campoNueva = new JPasswordField(18);
    private final JPasswordField campoConfirmar = new JPasswordField(18);
    private final JButton botonCambiar = new JButton("Cambiar contraseña");
    private final JButton botonCancelar = new JButton("Cancelar");
    private final JLabel estado = Formulario.estado();
    private String usuarioBuscado;

    /** @param alRecuperar recibe el usuario cuando se cambia la contrasena */
    public VentanaRecuperar(Window duena, ConexionServidor conexion, String usuario, Consumer<String> alRecuperar) {
        super(duena, "Chat - Recuperar acceso", ModalityType.APPLICATION_MODAL);
        this.conexion = conexion;
        this.alRecuperar = alRecuperar;

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Formulario f = new Formulario();
        f.agregarAncho(Formulario.titulo("Recuperar acceso"));
        JPanel filaUsuario = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        filaUsuario.add(campoUsuario);
        filaUsuario.add(new JLabel("  "));
        filaUsuario.add(botonBuscar);
        f.agregar("Usuario:", filaUsuario);
        f.agregar("Pregunta:", etiquetaPregunta);
        f.agregar("Respuesta:", campoRespuesta);
        f.agregar("Contraseña nueva:", campoNueva);
        f.agregar("Confirmar:", campoConfirmar);
        f.agregarAncho(estado);
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        botones.add(botonCancelar);
        botones.add(botonCambiar);
        f.agregarAncho(botones);
        setContentPane(f);
        pack();
        setResizable(false);
        setLocationRelativeTo(duena);

        pasoPregunta(false);
        botonBuscar.addActionListener(e -> buscarPregunta());
        campoUsuario.addActionListener(e -> buscarPregunta());
        botonCambiar.addActionListener(e -> cambiar());
        botonCancelar.addActionListener(e -> dispose());

        if (usuario != null && !usuario.isBlank()) {
            campoUsuario.setText(usuario);
            buscarPregunta();
        }
    }

    private void pasoPregunta(boolean activo) {
        campoRespuesta.setEnabled(activo);
        campoNueva.setEnabled(activo);
        campoConfirmar.setEnabled(activo);
        botonCambiar.setEnabled(activo);
        getRootPane().setDefaultButton(activo ? botonCambiar : botonBuscar);
    }

    private void buscarPregunta() {
        String usuario = campoUsuario.getText().trim();
        if (usuario.isEmpty()) {
            Formulario.mostrar(estado, "Escribe tu usuario", true);
            return;
        }
        botonBuscar.setEnabled(false);
        pasoPregunta(false);
        conexion.peticion(new Mensaje(TipoMensaje.RECUPERAR_ACCESO).put("paso", "pregunta").put("usuario", usuario), r -> {
            botonBuscar.setEnabled(true);
            if (r.getTipo() == TipoMensaje.OK) {
                usuarioBuscado = usuario;
                etiquetaPregunta.setText(r.get("pregunta"));
                Formulario.mostrar(estado, "Contesta tu pregunta y elige una contraseña nueva.", false);
                pasoPregunta(true);
                pack();
                campoRespuesta.requestFocusInWindow();
            } else {
                usuarioBuscado = null;
                etiquetaPregunta.setText("-");
                Formulario.mostrar(estado, r.get("texto"), true);
            }
        });
    }

    private void cambiar() {
        String respuesta = campoRespuesta.getText();
        String nueva = new String(campoNueva.getPassword());
        String error = respuesta.isBlank() ? "Escribe la respuesta" : ReglasCuenta.validarContrasena(nueva);
        if (error == null && !nueva.equals(new String(campoConfirmar.getPassword()))) {
            error = "Las contraseñas no coinciden";
        }
        if (error != null) {
            Formulario.mostrar(estado, error, true);
            return;
        }
        botonCambiar.setEnabled(false);
        conexion.peticion(new Mensaje(TipoMensaje.RECUPERAR_ACCESO)
                .put("paso", "cambiar")
                .put("usuario", usuarioBuscado)
                .put("respuesta", respuesta)
                .put("contrasena", nueva), r -> {
            botonCambiar.setEnabled(true);
            if (r.getTipo() == TipoMensaje.OK) {
                JOptionPane.showMessageDialog(this, "Listo. Tu contraseña cambió y tu cuenta está desbloqueada.",
                        "Acceso recuperado", JOptionPane.INFORMATION_MESSAGE);
                dispose();
                alRecuperar.accept(usuarioBuscado);
            } else {
                Formulario.mostrar(estado, r.get("texto"), true);
            }
        });
    }
}
