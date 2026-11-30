package chat.cliente;

import chat.cliente.acceso.VentanaLogin;
import chat.cliente.chatusuarios.GestorChatsUsuarios;
import chat.cliente.red.ConexionServidor;
import chat.cliente.usuarios.VentanaPrincipal;
import chat.comun.Configuracion;
import java.io.IOException;
import java.util.Properties;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Punto de entrada del cliente. Lo corre cada companero en su computadora.
 */
public class ClienteMain {

    public static void main(String[] args) {
        Properties config = Configuracion.cargar("cliente.properties");
        String host = config.getProperty("servidor.host", "localhost");
        int puerto = Integer.parseInt(config.getProperty("servidor.puerto", "5000"));

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignorada) {
            // se queda el aspecto por defecto de Java
        }

        System.out.println("Cliente de chat - conectando a " + host + ":" + puerto);
        ConexionServidor conexion;
        try {
            conexion = ConexionServidor.conectar(host, puerto);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null,
                    "No se pudo conectar al servidor " + host + ":" + puerto + "\n\n"
                    + "Revisa que el servidor esté corriendo y que servidor.host en\n"
                    + "cliente.properties tenga la IP correcta.",
                    "Chat - sin conexión", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(conexion::cerrar));

        SwingUtilities.invokeLater(() -> mostrarLogin(conexion));
    }

    /** Abre la ventana de login; al entrar abre la ventana principal y al cerrar sesion regresa aqui. */
    public static void mostrarLogin(ConexionServidor conexion) {
        new VentanaLogin(conexion, usuario -> abrirPrincipal(conexion)).setVisible(true);
    }

    private static void abrirPrincipal(ConexionServidor conexion) {
        GestorChatsUsuarios chatsUsuarios = new GestorChatsUsuarios(conexion);
        VentanaPrincipal principal = new VentanaPrincipal(conexion, () -> {
            chatsUsuarios.cerrarTodo();
            mostrarLogin(conexion);
        });
        principal.setAlAbrirChat(chatsUsuarios::abrir);
        principal.setVisible(true);
    }
}
