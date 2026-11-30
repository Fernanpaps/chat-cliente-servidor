package chat.cliente.acceso;

import chat.cliente.red.ConexionServidor;
import chat.comun.Mensaje;
import chat.comun.ReglasCuenta;
import chat.comun.TipoMensaje;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.WindowConstants;

/** Ventana para crear una cuenta nueva. */
public class VentanaRegistro extends JDialog {

    private static final String[] PREGUNTAS = {
        "¿Cómo se llamaba tu primera mascota?",
        "¿En qué ciudad naciste?",
        "¿Cuál es el nombre de tu escuela primaria?",
        "¿Cuál es tu comida favorita?",
        "¿Cómo se llama tu mejor amigo de la infancia?"
    };

    private final ConexionServidor conexion;
    private final Consumer<String> alCrear;
    private final JTextField campoUsuario = new JTextField(18);
    private final JPasswordField campoContrasena = new JPasswordField(18);
    private final JPasswordField campoConfirmar = new JPasswordField(18);
    private final JComboBox<String> campoPregunta = new JComboBox<>(PREGUNTAS);
    private final JTextField campoRespuesta = new JTextField(18);
    private final JButton botonCrear = new JButton("Crear cuenta");
    private final JButton botonCancelar = new JButton("Cancelar");
    private final JLabel estado = Formulario.estado();

    /** @param alCrear recibe el usuario cuando la cuenta se crea */
    public VentanaRegistro(Window duena, ConexionServidor conexion, Consumer<String> alCrear) {
        super(duena, "Chat - Crear cuenta", ModalityType.APPLICATION_MODAL);
        this.conexion = conexion;
        this.alCrear = alCrear;
        campoPregunta.setEditable(true);   // tambien puede escribir su propia pregunta

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Formulario f = new Formulario();
        f.agregarAncho(Formulario.titulo("Crear cuenta"));
        f.agregar("Usuario:", campoUsuario);
        f.agregar("Contraseña:", campoContrasena);
        f.agregar("Confirmar contraseña:", campoConfirmar);
        f.agregar("Pregunta de seguridad:", campoPregunta);
        f.agregar("Respuesta:", campoRespuesta);
        f.agregarAncho(new JLabel("<html><small>La pregunta sirve para recuperar tu cuenta si olvidas la"
                + " contraseña<br>o si se bloquea por " + ReglasCuenta.MAX_INTENTOS + " intentos fallidos.</small></html>"));
        f.agregarAncho(estado);
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        botones.add(botonCancelar);
        botones.add(botonCrear);
        f.agregarAncho(botones);
        setContentPane(f);
        getRootPane().setDefaultButton(botonCrear);
        pack();
        setResizable(false);
        setLocationRelativeTo(duena);

        botonCrear.addActionListener(e -> crear());
        botonCancelar.addActionListener(e -> dispose());
    }

    private void crear() {
        String usuario = campoUsuario.getText().trim();
        String contrasena = new String(campoContrasena.getPassword());
        String confirmar = new String(campoConfirmar.getPassword());
        Object seleccion = campoPregunta.getEditor().getItem();
        String pregunta = seleccion == null ? "" : seleccion.toString().trim();
        String respuesta = campoRespuesta.getText();

        String error = ReglasCuenta.validarUsuario(usuario);
        if (error == null) {
            error = ReglasCuenta.validarContrasena(contrasena);
        }
        if (error == null && !contrasena.equals(confirmar)) {
            error = "Las contraseñas no coinciden";
        }
        if (error == null) {
            error = ReglasCuenta.validarPregunta(pregunta, respuesta);
        }
        if (error != null) {
            Formulario.mostrar(estado, error, true);
            return;
        }

        botonCrear.setEnabled(false);
        Formulario.mostrar(estado, "Creando cuenta...", false);
        conexion.peticion(new Mensaje(TipoMensaje.REGISTRO)
                .put("usuario", usuario)
                .put("contrasena", contrasena)
                .put("pregunta", pregunta)
                .put("respuesta", respuesta), r -> {
            botonCrear.setEnabled(true);
            if (r.getTipo() == TipoMensaje.OK) {
                JOptionPane.showMessageDialog(this, "Cuenta " + usuario + " creada. Ya puedes iniciar sesión.",
                        "Cuenta creada", JOptionPane.INFORMATION_MESSAGE);
                dispose();
                alCrear.accept(usuario);
            } else {
                Formulario.mostrar(estado, r.get("texto"), true);
            }
        });
    }
}
