package chat.cliente;

import chat.comun.Configuracion;
import java.util.Properties;

/**
 * Punto de entrada del cliente. Lo corre cada companero en su computadora.
 */
public class ClienteMain {

    public static void main(String[] args) {
        Properties config = Configuracion.cargar("cliente.properties");
        String host = config.getProperty("servidor.host", "localhost");
        int puerto = Integer.parseInt(config.getProperty("servidor.puerto", "5000"));

        System.out.println("Cliente de chat - servidor " + host + ":" + puerto);

        // TODO Integrante 2: crear la conexion compartida con el servidor
        //      (un hilo que escuche eventos sin congelar la interfaz).
        // TODO Integrante 4: mostrar la ventana de login.
    }
}
