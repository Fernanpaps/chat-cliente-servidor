package chat.servidor.red;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Servidor de sockets TCP: acepta varios clientes a la vez (un hilo por
 * cliente) y le pasa cada mensaje al {@link Enrutador}.
 *
 * Uso desde ServidorMain:
 * <pre>
 * Servidor servidor = new Servidor(5000);
 * servidor.getEnrutador().registrar(TipoMensaje.X, manejador);
 * servidor.alConectarse(usuario -&gt; ...);
 * servidor.alDesconectarse(usuario -&gt; ...);
 * servidor.iniciar();   // se queda aceptando clientes
 * </pre>
 */
public class Servidor {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final int puerto;
    private final Conexiones conexiones = new Conexiones();
    private final Enrutador enrutador = new Enrutador(this);
    private final List<Consumer<String>> oyentesConexion = new CopyOnWriteArrayList<>();
    private final List<Consumer<String>> oyentesDesconexion = new CopyOnWriteArrayList<>();
    private final AtomicInteger contadorClientes = new AtomicInteger();
    private volatile ServerSocket serverSocket;

    public Servidor(int puerto) {
        this.puerto = puerto;
    }

    /** Abre el puerto y acepta clientes. No regresa hasta que se llama a {@link #detener()}. */
    public void iniciar() throws IOException {
        serverSocket = new ServerSocket(puerto);
        log("Servidor escuchando en el puerto " + puerto);
        while (!serverSocket.isClosed()) {
            Socket socket;
            try {
                socket = serverSocket.accept();
            } catch (SocketException e) {
                break; // detener() cerro el ServerSocket
            }
            try {
                socket.setTcpNoDelay(true);
                ConexionCliente conexion = new ConexionCliente(socket, this);
                Thread hilo = new Thread(conexion, "cliente-" + contadorClientes.incrementAndGet());
                hilo.setDaemon(true);
                hilo.start();
            } catch (IOException e) {
                log("No se pudo atender al cliente " + socket.getInetAddress() + ": " + e);
                socket.close();
            }
        }
        log("Servidor detenido");
    }

    public void detener() {
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException ignorada) {
            // ya estaba cerrado
        }
    }

    /** Se llama con el nombre de usuario cada vez que alguien inicia sesion. */
    public void alConectarse(Consumer<String> oyente) {
        oyentesConexion.add(oyente);
    }

    /** Se llama con el nombre de usuario cuando cierra sesion o se desconecta. */
    public void alDesconectarse(Consumer<String> oyente) {
        oyentesDesconexion.add(oyente);
    }

    void notificarConexion(String usuario) {
        avisar(oyentesConexion, usuario);
    }

    void notificarDesconexion(String usuario) {
        avisar(oyentesDesconexion, usuario);
    }

    private static void avisar(List<Consumer<String>> oyentes, String usuario) {
        for (Consumer<String> oyente : oyentes) {
            try {
                oyente.accept(usuario);
            } catch (RuntimeException e) {
                log("Error en un oyente de " + usuario + ": " + e);
            }
        }
    }

    public Conexiones getConexiones() {
        return conexiones;
    }

    public Enrutador getEnrutador() {
        return enrutador;
    }

    public int getPuerto() {
        return puerto;
    }

    /**
     * Mensaje en la consola del servidor.
     * TODO Integrante 3: mandarlo tambien al log de eventos.
     */
    public static void log(String texto) {
        System.out.println("[" + LocalTime.now().format(HORA) + "] " + texto);
    }
}
