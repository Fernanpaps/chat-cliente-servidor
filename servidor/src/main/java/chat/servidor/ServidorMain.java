package chat.servidor;

import chat.comun.Configuracion;
import chat.servidor.acceso.ManejadorAcceso;
import chat.servidor.amistades.ManejadorAmistades;
import chat.servidor.bd.AmistadDAO;
import chat.servidor.bd.BaseDatos;
import chat.servidor.bd.GrupoDAO;
import chat.servidor.bd.MensajeAmigoDAO;
import chat.servidor.bd.MensajeGrupoDAO;
import chat.servidor.bd.UsuarioDAO;
import chat.servidor.chatamigos.ManejadorChatAmigos;
import chat.servidor.chatgrupos.ManejadorChatGrupos;
import chat.servidor.chatusuarios.ManejadorChatUsuarios;
import chat.servidor.grupos.ManejadorGrupos;
import chat.servidor.log.Bitacora;
import chat.servidor.presencia.ManejadorPresencia;
import chat.servidor.red.Servidor;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.net.BindException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Properties;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Punto de entrada del servidor. Corre en la laptop que hace de servidor y
 * abre la ventana del servidor (historial en vivo). Con el argumento
 * {@code --sin-ventana} corre solo en consola.
 */
public class ServidorMain {

    public static void main(String[] args) {
        boolean conVentana = !GraphicsEnvironment.isHeadless() && !Arrays.asList(args).contains("--sin-ventana");
        if (conVentana) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignorada) {
                // aspecto por defecto
            }
        }
        Properties config = Configuracion.cargar("servidor.properties");
        int puerto = Integer.parseInt(config.getProperty("servidor.puerto", "5000"));

        // Base de datos: sin ella el servidor no puede guardar cuentas ni historiales.
        BaseDatos bd = new BaseDatos(config);
        try {
            bd.verificar();
            bd.actualizarEsquema();
        } catch (SQLException e) {
            fallar(conVentana, "No se pudo usar la base de datos " + bd.getDescripcion() + "\n\n" + e.getMessage());
            return;
        }

        // Log de eventos: consola + ventana + logs/servidor-AAAA-MM-DD.log + tabla log_eventos.
        try {
            Bitacora.iniciar(Path.of(config.getProperty("log.carpeta", "logs")), bd);
        } catch (IOException e) {
            System.err.println("No se pudo crear el archivo de log (" + e.getMessage()
                    + "). El log solo saldra en la consola.");
        }

        Servidor servidor = new Servidor(puerto);
        if (conVentana) {
            try {
                SwingUtilities.invokeAndWait(() -> new VentanaServidor(servidor).setVisible(true));
            } catch (Exception e) {
                System.err.println("No se pudo abrir la ventana del servidor: " + e);
            }
        }
        Bitacora.registrar("BD", "Conectado a " + bd.getDescripcion());

        UsuarioDAO usuarios = new UsuarioDAO(bd);
        AmistadDAO amistades = new AmistadDAO(bd);
        MensajeAmigoDAO mensajesAmigos = new MensajeAmigoDAO(bd);
        GrupoDAO grupos = new GrupoDAO(bd);

        // Integrante 4 - Acceso y cuentas (incluye eliminar la cuenta en cascada)
        ManejadorAcceso acceso = new ManejadorAcceso(usuarios);
        acceso.registrarEn(servidor);

        // Integrante 5 - Lista global y presencia
        ManejadorPresencia presencia = new ManejadorPresencia(usuarios);
        presencia.registrarEn(servidor, acceso);

        // Integrante 6 - Chat de Usuarios (temporal, en memoria)
        new ManejadorChatUsuarios().registrarEn(servidor);

        // Integrante 7 - Amistades e invitaciones (persistentes)
        new ManejadorAmistades(usuarios, amistades, mensajesAmigos).registrarEn(servidor);

        // Integrante 8 - Chat de Amigos (persistente)
        ManejadorChatAmigos chatAmigos = new ManejadorChatAmigos(amistades, mensajesAmigos);
        chatAmigos.registrarEn(servidor);

        // Integrante 9 - Administracion de grupos (minimo 3 contando invitaciones;
        // solo se invita a amigos y la invitacion llega por el chat de amigos)
        ManejadorGrupos manejadorGrupos = new ManejadorGrupos(usuarios, grupos, amistades, chatAmigos);
        manejadorGrupos.registrarEn(servidor);
        acceso.antesDeEliminarCuenta(manejadorGrupos::cuentaEliminada);

        // Integrante 10 - Chat de Grupos (persistente, historial completo)
        new ManejadorChatGrupos(grupos, new MensajeGrupoDAO(bd)).registrarEn(servidor);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            servidor.detener();
            Bitacora.registrar("SERVIDOR", "Servidor apagado");
            Bitacora.detener();
        }));
        try {
            servidor.iniciar();
        } catch (BindException e) {
            fallar(conVentana, "El puerto " + puerto + " ya está en uso.\nCierra el otro servidor"
                    + " o cambia servidor.puerto en servidor.properties.");
        } catch (IOException e) {
            fallar(conVentana, "No se pudo iniciar el servidor: " + e.getMessage());
        }
    }

    private static void fallar(boolean conVentana, String texto) {
        System.err.println(texto);
        if (conVentana) {
            JOptionPane.showMessageDialog(null, texto, "Servidor de chat", JOptionPane.ERROR_MESSAGE);
        }
        System.exit(1);
    }
}
