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
import chat.servidor.grupos.ManejadorGrupos;
import chat.servidor.chatusuarios.ManejadorChatUsuarios;
import chat.servidor.log.Bitacora;
import chat.servidor.presencia.ManejadorPresencia;
import chat.servidor.red.Servidor;
import java.io.IOException;
import java.net.BindException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Punto de entrada del servidor. Corre en la laptop que hace de servidor.
 */
public class ServidorMain {

    public static void main(String[] args) {
        Properties config = Configuracion.cargar("servidor.properties");
        int puerto = Integer.parseInt(config.getProperty("servidor.puerto", "5000"));

        // Base de datos: sin ella el servidor no puede guardar cuentas ni historiales.
        BaseDatos bd = new BaseDatos(config);
        try {
            bd.verificar();
        } catch (SQLException e) {
            System.err.println("No se pudo usar la base de datos " + bd.getDescripcion());
            System.err.println(e.getMessage());
            System.exit(1);
            return;
        }

        // Log de eventos: consola + logs/servidor-AAAA-MM-DD.log + tabla log_eventos.
        try {
            Bitacora.iniciar(Path.of(config.getProperty("log.carpeta", "logs")), bd);
        } catch (IOException e) {
            System.err.println("No se pudo crear el archivo de log (" + e.getMessage()
                    + "). El log solo saldra en la consola.");
        }
        Bitacora.registrar("BD", "Conectado a " + bd.getDescripcion());

        Servidor servidor = new Servidor(puerto);
        UsuarioDAO usuarios = new UsuarioDAO(bd);

        // Integrante 4 - Acceso y cuentas
        ManejadorAcceso acceso = new ManejadorAcceso(usuarios);
        acceso.registrarEn(servidor);

        // Integrante 5 - Lista global y presencia
        new ManejadorPresencia(usuarios).registrarEn(servidor, acceso);

        // Integrante 6 - Chat de Usuarios (temporal, en memoria)
        new ManejadorChatUsuarios().registrarEn(servidor);

        // Integrante 7 - Amistades e invitaciones (persistentes)
        AmistadDAO amistades = new AmistadDAO(bd);
        new ManejadorAmistades(usuarios, amistades).registrarEn(servidor);

        // Integrante 8 - Chat de Amigos (persistente)
        new ManejadorChatAmigos(amistades, new MensajeAmigoDAO(bd)).registrarEn(servidor);

        // Integrante 9 - Administracion de grupos (minimo 3 contando invitaciones)
        GrupoDAO grupos = new GrupoDAO(bd);
        new ManejadorGrupos(usuarios, grupos, amistades).registrarEn(servidor);

        // Integrante 10 - Chat de Grupos (persistente, historial completo)
        new ManejadorChatGrupos(grupos, new MensajeGrupoDAO(bd)).registrarEn(servidor);

        // Aqui cada modulo registra lo que hace con sus tipos de mensaje con
        //   servidor.getEnrutador().registrar(TipoMensaje.X, manejador);
        // y si necesita enterarse de quien entra o sale:
        //   servidor.alConectarse(usuario -> ...);
        //   servidor.alDesconectarse(usuario -> ...);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            servidor.detener();
            Bitacora.registrar("SERVIDOR", "Servidor apagado");
            Bitacora.detener();
        }));
        try {
            servidor.iniciar();
        } catch (BindException e) {
            Bitacora.registrar("SERVIDOR", "El puerto " + puerto + " ya esta en uso. Cierra el otro"
                    + " servidor o cambia servidor.puerto en servidor.properties.");
        } catch (IOException e) {
            Bitacora.error("SERVIDOR", "No se pudo iniciar el servidor", e);
        }
    }
}
