package chat.servidor.red;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Un cliente conectado al servidor. Cada una corre en su propio hilo, lee
 * los {@link Mensaje} que manda ese cliente y se los pasa al {@link Enrutador}.
 *
 * Al principio la conexion es anonima. Cuando el login sale bien, el modulo
 * de acceso llama a {@link #identificar(String)} y desde ahi la conexion
 * queda asociada a ese usuario.
 *
 * Respuestas: {@link #responderOk} y {@link #responderError} mandan un
 * mensaje OK / ERROR con el dato {@code "respuestaA"} = tipo de la peticion,
 * para que el cliente sepa a que le estan contestando. ERROR lleva ademas
 * {@code "texto"} con la explicacion. Si la peticion traia {@code "idPeticion"},
 * la respuesta lo regresa igual (asi el cliente empata pregunta y respuesta).
 */
public class ConexionCliente implements Runnable {

    private final Socket socket;
    private final Servidor servidor;
    private final ObjectOutputStream salida;
    private final AtomicBoolean cerrada = new AtomicBoolean(false);
    private volatile String usuario;

    ConexionCliente(Socket socket, Servidor servidor) throws IOException {
        this.socket = socket;
        this.servidor = servidor;
        // La salida se crea y se vacia primero: el ObjectInputStream del otro
        // lado se queda esperando este encabezado.
        this.salida = new ObjectOutputStream(socket.getOutputStream());
        this.salida.flush();
    }

    @Override
    public void run() {
        Servidor.log("Cliente conectado desde " + getDireccion());
        try (ObjectInputStream entrada = new ObjectInputStream(socket.getInputStream())) {
            while (!cerrada.get()) {
                Object leido = entrada.readObject();
                if (leido instanceof Mensaje) {
                    servidor.getEnrutador().enrutar(this, (Mensaje) leido);
                } else {
                    Servidor.log("Objeto desconocido de " + this + ": " + leido);
                }
            }
        } catch (EOFException | SocketException e) {
            // El cliente cerro la ventana o se cayo la red: es normal.
        } catch (IOException | ClassNotFoundException e) {
            Servidor.log("Error leyendo de " + this + ": " + e);
        } finally {
            cerrar();
        }
    }

    /**
     * Asocia esta conexion a un usuario (despues de un login correcto).
     *
     * @return false si ese usuario ya esta conectado en otra parte
     */
    public synchronized boolean identificar(String usuario) {
        if (usuario == null || usuario.isBlank()) {
            throw new IllegalArgumentException("usuario vacio");
        }
        if (this.usuario != null) {
            return this.usuario.equals(usuario);
        }
        if (!servidor.getConexiones().registrar(usuario, this)) {
            return false;
        }
        this.usuario = usuario;
        Servidor.log("Sesion iniciada: " + usuario + " (" + getDireccion() + ")");
        servidor.notificarConexion(usuario);
        return true;
    }

    /**
     * Termina la sesion (LOGOUT) pero deja el socket abierto para que el
     * cliente pueda volver a iniciar sesion.
     */
    public synchronized void cerrarSesion() {
        String anterior = usuario;
        if (anterior == null) {
            return;
        }
        usuario = null;
        servidor.getConexiones().quitar(anterior, this);
        Servidor.log("Sesion terminada: " + anterior);
        servidor.notificarDesconexion(anterior);
    }

    /** Cierra el socket y termina la sesion si habia una. */
    public void cerrar() {
        if (!cerrada.compareAndSet(false, true)) {
            return;
        }
        cerrarSesion();
        try {
            socket.close();
        } catch (IOException ignorada) {
            // ya estaba cerrado
        }
        Servidor.log("Cliente desconectado: " + getDireccion());
    }

    /**
     * Manda un mensaje a este cliente. Se puede llamar desde cualquier hilo.
     *
     * @return false si la conexion ya no sirve (y la cierra)
     */
    public boolean enviar(Mensaje mensaje) {
        if (cerrada.get()) {
            return false;
        }
        synchronized (salida) {
            try {
                salida.writeObject(mensaje);
                // reset: si el mismo objeto se manda otra vez con cambios,
                // que viaje completo y no como referencia al anterior.
                salida.reset();
                salida.flush();
                return true;
            } catch (IOException e) {
                Servidor.log("No se pudo enviar a " + this + ": " + e);
            }
        }
        cerrar();
        return false;
    }

    /**
     * Crea la respuesta (OK o ERROR) a una peticion, con "respuestaA" y el
     * "idPeticion" que mando el cliente. Sirve para agregarle datos antes de
     * enviarla: {@code conexion.enviar(ConexionCliente.respuesta(peticion, OK).put("x", y))}.
     */
    public static Mensaje respuesta(Mensaje peticion, TipoMensaje tipo) {
        Mensaje r = new Mensaje(tipo).put("respuestaA", peticion.getTipo().name());
        String id = peticion.get("idPeticion");
        if (id != null) {
            r.put("idPeticion", id);
        }
        return r;
    }

    public boolean responderOk(Mensaje peticion) {
        return enviar(respuesta(peticion, TipoMensaje.OK));
    }

    public boolean responderError(Mensaje peticion, String texto) {
        return enviar(respuesta(peticion, TipoMensaje.ERROR).put("texto", texto));
    }

    /** Usuario de esta conexion, o null si aun no inicia sesion. */
    public String getUsuario() {
        return usuario;
    }

    public boolean estaIdentificado() {
        return usuario != null;
    }

    public String getDireccion() {
        return socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
    }

    @Override
    public String toString() {
        return usuario != null ? usuario : getDireccion();
    }
}
