package chat.servidor;

import chat.comun.Configuracion;
import chat.servidor.red.Servidor;
import java.io.IOException;
import java.net.BindException;
import java.util.Properties;

/**
 * Punto de entrada del servidor. Corre en la laptop que hace de servidor.
 */
public class ServidorMain {

    public static void main(String[] args) {
        Properties config = Configuracion.cargar("servidor.properties");
        int puerto = Integer.parseInt(config.getProperty("servidor.puerto", "5000"));

        Servidor servidor = new Servidor(puerto);

        // TODO Integrante 3: inicializar la conexion a MySQL y el log de eventos.

        // Aqui cada modulo registra lo que hace con sus tipos de mensaje, por ejemplo:
        //   servidor.getEnrutador().registrar(TipoMensaje.LOGIN, new ManejadorLogin(...));
        // y si necesita enterarse de quien entra o sale:
        //   servidor.alConectarse(usuario -> ...);
        //   servidor.alDesconectarse(usuario -> ...);

        Runtime.getRuntime().addShutdownHook(new Thread(servidor::detener));
        try {
            servidor.iniciar();
        } catch (BindException e) {
            System.err.println("El puerto " + puerto + " ya esta en uso. Cierra el otro servidor"
                    + " o cambia servidor.puerto en servidor.properties.");
        } catch (IOException e) {
            System.err.println("No se pudo iniciar el servidor: " + e.getMessage());
        }
    }
}
