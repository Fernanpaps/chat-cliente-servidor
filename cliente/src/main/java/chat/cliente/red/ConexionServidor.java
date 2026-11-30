package chat.cliente.red;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

/**
 * La conexion con el servidor que comparten todas las ventanas del cliente.
 *
 * <ul>
 * <li>Un hilo aparte escucha al servidor todo el tiempo, asi la interfaz
 *     nunca se congela esperando mensajes.</li>
 * <li>Los envios tambien salen en otro hilo: {@link #enviar} regresa de
 *     inmediato aunque la red este lenta.</li>
 * <li>Todos los avisos (oyentes y respuestas) se ejecutan en el hilo de
 *     Swing, asi que dentro de ellos se pueden modificar las ventanas
 *     directamente.</li>
 * </ul>
 *
 * Uso tipico:
 * <pre>
 * ConexionServidor.conectar("192.168.1.10", 5000);       // una vez, en ClienteMain
 * ConexionServidor con = ConexionServidor.get();          // desde cualquier ventana
 *
 * con.peticion(new Mensaje(TipoMensaje.LOGIN).put("usuario", u).put("contrasena", c),
 *         r -&gt; { if (r.getTipo() == TipoMensaje.OK) abrirVentanaPrincipal(); else mostrar(r.get("texto")); });
 *
 * con.alRecibir(TipoMensaje.MENSAJE_USUARIO, m -&gt; areaChat.append(m.get("texto")));
 * con.enviar(new Mensaje(TipoMensaje.MENSAJE_USUARIO).setDestinatario("beto").put("texto", "hola"));
 * </pre>
 */
public class ConexionServidor {

    private static final int ESPERA_CONEXION_MS = 5000;
    private static volatile ConexionServidor actual;

    private final Socket socket;
    private final ObjectOutputStream salida;
    private final ObjectInputStream entrada;
    private final ExecutorService envios;
    private final Map<TipoMensaje, List<Consumer<Mensaje>>> oyentes = new ConcurrentHashMap<>();
    private final List<Consumer<Mensaje>> oyentesTodos = new CopyOnWriteArrayList<>();
    private final List<Runnable> oyentesDesconexion = new CopyOnWriteArrayList<>();
    private final Map<String, Consumer<Mensaje>> pendientes = new ConcurrentHashMap<>();
    private final AtomicLong siguienteId = new AtomicLong();
    private final AtomicBoolean cerrada = new AtomicBoolean(false);
    private volatile String usuario;

    /** Conecta con el servidor y la deja como la conexion compartida ({@link #get()}). */
    public static synchronized ConexionServidor conectar(String host, int puerto) throws IOException {
        if (actual != null) {
            actual.cerrar();
        }
        actual = new ConexionServidor(host, puerto);
        return actual;
    }

    /** La conexion compartida. Antes hay que llamar a {@link #conectar}. */
    public static ConexionServidor get() {
        ConexionServidor c = actual;
        if (c == null) {
            throw new IllegalStateException("No hay conexion: primero llama a ConexionServidor.conectar(...)");
        }
        return c;
    }

    /** Crea una conexion independiente (normalmente se usa {@link #conectar}). */
    public ConexionServidor(String host, int puerto) throws IOException {
        socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, puerto), ESPERA_CONEXION_MS);
            socket.setTcpNoDelay(true);
            // Primero la salida y vaciarla: el servidor espera este encabezado.
            salida = new ObjectOutputStream(socket.getOutputStream());
            salida.flush();
            entrada = new ObjectInputStream(socket.getInputStream());
        } catch (IOException e) {
            socket.close();
            throw e;
        }
        envios = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "envios-servidor");
            t.setDaemon(true);
            return t;
        });
        Thread lector = new Thread(this::escuchar, "escucha-servidor");
        lector.setDaemon(true);
        lector.start();
    }

    // ------------------------------------------------------------ enviar

    /** Manda un mensaje al servidor sin esperar respuesta. Regresa de inmediato. */
    public void enviar(Mensaje mensaje) {
        if (cerrada.get()) {
            System.err.println("No se envio (sin conexion): " + mensaje);
            return;
        }
        try {
            envios.execute(() -> {
                try {
                    synchronized (salida) {
                        salida.writeObject(mensaje);
                        salida.reset();
                        salida.flush();
                    }
                } catch (IOException e) {
                    perderConexion();
                }
            });
        } catch (RejectedExecutionException e) {
            // la conexion se cerro justo ahora
            System.err.println("No se envio (sin conexion): " + mensaje);
        }
    }

    /**
     * Manda una peticion y llama a {@code alResponder} (en el hilo de Swing)
     * cuando el servidor conteste con OK o ERROR.
     *
     * Usala solo con peticiones que el servidor siempre contesta (LOGIN,
     * REGISTRO, CREAR_GRUPO...). Si se pierde la conexion antes de la
     * respuesta, {@code alResponder} recibe un ERROR.
     */
    public void peticion(Mensaje mensaje, Consumer<Mensaje> alResponder) {
        String id = Long.toString(siguienteId.incrementAndGet());
        mensaje.put("idPeticion", id);
        pendientes.put(id, alResponder);
        enviar(mensaje);
        if (cerrada.get() && pendientes.remove(id) != null) {
            SwingUtilities.invokeLater(() -> ejecutar(alResponder, errorSinConexion(mensaje)));
        }
    }

    // ------------------------------------------------------------ escuchar

    /** Avisa cada vez que llega un mensaje de ese tipo (en el hilo de Swing). */
    public void alRecibir(TipoMensaje tipo, Consumer<Mensaje> oyente) {
        oyentes.computeIfAbsent(tipo, t -> new CopyOnWriteArrayList<>()).add(oyente);
    }

    /** Deja de avisar a ese oyente (por ejemplo, al cerrar una ventana). */
    public void quitarOyente(TipoMensaje tipo, Consumer<Mensaje> oyente) {
        List<Consumer<Mensaje>> lista = oyentes.get(tipo);
        if (lista != null) {
            lista.remove(oyente);
        }
    }

    /** Avisa de todos los mensajes que lleguen, de cualquier tipo. */
    public void alRecibirCualquiera(Consumer<Mensaje> oyente) {
        oyentesTodos.add(oyente);
    }

    public void quitarOyente(Consumer<Mensaje> oyente) {
        oyentesTodos.remove(oyente);
    }

    /** Avisa (en el hilo de Swing) si se cae la conexion con el servidor. */
    public void alDesconectarse(Runnable oyente) {
        oyentesDesconexion.add(oyente);
    }

    private void escuchar() {
        try {
            while (!cerrada.get()) {
                Object leido = entrada.readObject();
                if (leido instanceof Mensaje) {
                    despachar((Mensaje) leido);
                }
            }
        } catch (IOException | ClassNotFoundException e) {
            // el servidor se cerro o se cayo la red
        } finally {
            perderConexion();
        }
    }

    private void despachar(Mensaje mensaje) {
        String id = mensaje.get("idPeticion");
        boolean esRespuesta = mensaje.getTipo() == TipoMensaje.OK || mensaje.getTipo() == TipoMensaje.ERROR;
        Consumer<Mensaje> respuesta = (esRespuesta && id != null) ? pendientes.remove(id) : null;

        SwingUtilities.invokeLater(() -> {
            if (respuesta != null) {
                ejecutar(respuesta, mensaje);
            } else {
                List<Consumer<Mensaje>> lista = oyentes.get(mensaje.getTipo());
                if (lista != null) {
                    for (Consumer<Mensaje> oyente : lista) {
                        ejecutar(oyente, mensaje);
                    }
                }
            }
            for (Consumer<Mensaje> oyente : oyentesTodos) {
                ejecutar(oyente, mensaje);
            }
        });
    }

    private static void ejecutar(Consumer<Mensaje> oyente, Mensaje mensaje) {
        try {
            oyente.accept(mensaje);
        } catch (RuntimeException e) {
            System.err.println("Error atendiendo " + mensaje.getTipo() + ": " + e);
            e.printStackTrace();
        }
    }

    // ------------------------------------------------------------ cerrar

    /** Cierra la conexion a proposito (por ejemplo al salir del programa). No avisa a los oyentes. */
    public void cerrar() {
        if (cerrada.compareAndSet(false, true)) {
            cerrarSocket();
            pendientes.clear();
        }
    }

    private void perderConexion() {
        if (!cerrada.compareAndSet(false, true)) {
            return;
        }
        cerrarSocket();
        List<Map.Entry<String, Consumer<Mensaje>>> sinRespuesta = List.copyOf(pendientes.entrySet());
        pendientes.clear();
        SwingUtilities.invokeLater(() -> {
            for (Map.Entry<String, Consumer<Mensaje>> e : sinRespuesta) {
                ejecutar(e.getValue(), new Mensaje(TipoMensaje.ERROR)
                        .put("idPeticion", e.getKey())
                        .put("texto", "Se perdio la conexion con el servidor"));
            }
            for (Runnable oyente : oyentesDesconexion) {
                try {
                    oyente.run();
                } catch (RuntimeException ex) {
                    System.err.println("Error en oyente de desconexion: " + ex);
                }
            }
        });
    }

    private void cerrarSocket() {
        envios.shutdown();
        try {
            socket.close();
        } catch (IOException ignorada) {
            // ya estaba cerrado
        }
    }

    private static Mensaje errorSinConexion(Mensaje peticion) {
        return new Mensaje(TipoMensaje.ERROR)
                .put("respuestaA", peticion.getTipo().name())
                .put("texto", "No hay conexion con el servidor");
    }

    // ------------------------------------------------------------ datos

    public boolean estaConectada() {
        return !cerrada.get();
    }

    /** Usuario con sesion iniciada en este cliente (lo pone el login), o null. */
    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public String getServidor() {
        return socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
    }
}
