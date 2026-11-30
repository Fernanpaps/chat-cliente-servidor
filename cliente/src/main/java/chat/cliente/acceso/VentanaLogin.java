package chat.cliente.acceso;

import chat.cliente.red.ConexionServidor;
import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.WindowConstants;

/**
 * Ventana de inicio de sesion. Desde aqui tambien se abre el registro de
 * cuenta nueva y la recuperacion de acceso.
 */
public class VentanaLogin extends JFrame {

    private final ConexionServidor conexion;
    private final Consumer<String> alEntrar;
    private final JTextField campoUsuario = new JTextField(16);
    private final JPasswordField campoContrasena = new JPasswordField(16);
    private final JButton botonEntrar = new JButton("Entrar");
    private final JButton enlaceRegistro = Formulario.enlace("Crear cuenta nueva");
    private final JButton enlaceRecuperar = Formulario.enlace("Olvidé mi contraseña / cuenta bloqueada");
    private final JLabel estado = Formulario.estado();

    /**
     * @param alEntrar se llama (en el hilo de Swing) con el usuario cuando el login sale bien;
     *                 debe abrir la ventana principal
     */
    public VentanaLogin(ConexionServidor conexion, Consumer<String> alEntrar) {
        super("Chat - Iniciar sesión");
        this.conexion = conexion;
        this.alEntrar = alEntrar;
        armar();

        botonEntrar.addActionListener(e -> entrar());
        enlaceRegistro.addActionListener(e -> new VentanaRegistro(this, conexion, this::setUsuario).setVisible(true));
        enlaceRecuperar.addActionListener(e -> abrirRecuperar());

        conexion.alDesconectarse(() -> {
            if (isDisplayable()) {
                JOptionPane.showMessageDialog(this, "Se perdió la conexión con el servidor.",
                        "Chat", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    private void armar() {
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        Formulario f = new Formulario();
        f.agregarAncho(Formulario.titulo("Iniciar sesión"));
        f.agregarAncho(new JLabel("Servidor: " + conexion.getServidor()));
        f.agregar("Usuario:", campoUsuario);
        f.agregar("Contraseña:", campoContrasena);
        f.agregarAncho(estado);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        botones.add(botonEntrar);
        f.agregarAncho(botones);

        JPanel enlaces = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        enlaces.add(enlaceRegistro);
        enlaces.add(enlaceRecuperar);

        getContentPane().add(f, BorderLayout.CENTER);
        getContentPane().add(enlaces, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(botonEntrar);
        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    private void entrar() {
        String usuario = campoUsuario.getText().trim();
        String contrasena = new String(campoContrasena.getPassword());
        if (usuario.isEmpty() || contrasena.isEmpty()) {
            Formulario.mostrar(estado, "Escribe tu usuario y tu contraseña", true);
            return;
        }
        ocupado(true);
        Formulario.mostrar(estado, "Entrando...", false);
        Mensaje login = new Mensaje(TipoMensaje.LOGIN).put("usuario", usuario).put("contrasena", contrasena);
        conexion.peticion(login, r -> {
            ocupado(false);
            if (r.getTipo() == TipoMensaje.OK) {
                String nombre = r.get("usuario") != null ? r.get("usuario") : usuario;
                conexion.setUsuario(nombre);
                dispose();
                alEntrar.accept(nombre);
                return;
            }
            campoContrasena.setText("");
            Formulario.mostrar(estado, r.get("texto"), true);
            if (TipoMensaje.CUENTA_BLOQUEADA.name().equals(r.get("motivo"))) {
                int opcion = JOptionPane.showConfirmDialog(this,
                        r.get("texto") + "\n\n¿Quieres recuperar el acceso ahora?",
                        "Cuenta bloqueada", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (opcion == JOptionPane.YES_OPTION) {
                    abrirRecuperar();
                }
            } else {
                campoContrasena.requestFocusInWindow();
            }
        });
    }

    private void abrirRecuperar() {
        new VentanaRecuperar(this, conexion, campoUsuario.getText().trim(), u -> {
            setUsuario(u);
            Formulario.mostrar(estado, "Contraseña cambiada. Ya puedes entrar.", false);
        }).setVisible(true);
    }

    private void ocupado(boolean si) {
        botonEntrar.setEnabled(!si);
        campoUsuario.setEnabled(!si);
        campoContrasena.setEnabled(!si);
    }

    /** Pone el usuario en el campo y deja el cursor en la contrasena. */
    public void setUsuario(String usuario) {
        campoUsuario.setText(usuario);
        campoContrasena.setText("");
        campoContrasena.requestFocusInWindow();
    }
}
