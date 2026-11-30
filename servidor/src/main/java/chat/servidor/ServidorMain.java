package chat.servidor;

import chat.comun.Configuracion;
import java.util.Properties;

/**
 * Punto de entrada del servidor. Corre en la laptop que hace de servidor.
 */
public class ServidorMain {

    public static void main(String[] args) {
        Properties config = Configuracion.cargar("servidor.properties");
        int puerto = Integer.parseInt(config.getProperty("servidor.puerto", "5000"));

        System.out.println("Servidor de chat - puerto " + puerto);

        // TODO Integrante 1: abrir el ServerSocket en 'puerto', aceptar varios
        //      clientes a la vez (un hilo por cliente) y enrutar cada Mensaje.
        // TODO Integrante 3: inicializar la conexion a MySQL y el log de eventos.
    }
}
