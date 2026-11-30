package chat.servidor.log;

import chat.servidor.bd.BaseDatos;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Log de TODO lo que pasa en el servidor.
 *
 * Cada evento se escribe en tres lugares:
 * <ol>
 * <li>la consola del servidor (al momento),</li>
 * <li>el archivo {@code logs/servidor-AAAA-MM-DD.log} (en NetBeans queda en la carpeta servidor/),</li>
 * <li>la tabla {@code log_eventos} de MySQL.</li>
 * </ol>
 * El archivo y la BD se escriben en un hilo aparte, asi registrar un evento
 * nunca hace esperar a los clientes.
 *
 * Uso desde cualquier modulo del servidor:
 * <pre>
 * Bitacora.registrar("ACCESO", "ana", "Inicio de sesion correcto");
 * Bitacora.registrar("GRUPOS", "ana", "Creo el grupo 'Equipo' (id 4)");
 * Bitacora.error("BD", "No se pudo guardar el mensaje", e);
 * </pre>
 * Categorias sugeridas: SERVIDOR, RED, BD, ACCESO, PRESENCIA, CHAT_USUARIOS,
 * AMISTADES, CHAT_AMIGOS, GRUPOS, CHAT_GRUPOS.
 */
public final class Bitacora {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final int MAX_DESCRIPCION = 1000;

    private static final ExecutorService ESCRITOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "bitacora");
        t.setDaemon(true);
        return t;
    });

    private static volatile BufferedWriter archivo;
    private static volatile Path rutaArchivo;
    private static volatile BaseDatos bd;
    private static volatile boolean avisoErrorBd;

    private Bitacora() {
    }

    /**
     * Empieza a guardar el log en archivo y en la BD. Antes de llamarlo los
     * eventos solo salen en la consola.
     *
     * @param carpeta carpeta de los archivos de log (se crea si no existe)
     * @param baseDatos donde guardar los eventos, o null para no usar la BD
     */
    public static synchronized void iniciar(Path carpeta, BaseDatos baseDatos) throws IOException {
        Files.createDirectories(carpeta);
        Path ruta = carpeta.resolve("servidor-" + LocalDate.now() + ".log");
        archivo = Files.newBufferedWriter(ruta, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        rutaArchivo = ruta.toAbsolutePath();
        bd = baseDatos;
        registrar("SERVIDOR", null, "Log iniciado: " + rutaArchivo);
    }

    public static void registrar(String categoria, String descripcion) {
        registrar(categoria, null, descripcion);
    }

    /**
     * Registra un evento.
     *
     * @param categoria de que modulo viene (ACCESO, GRUPOS...)
     * @param usuario a quien le paso, o null
     * @param descripcion que paso
     */
    public static void registrar(String categoria, String usuario, String descripcion) {
        LocalDateTime ahora = LocalDateTime.now();
        String quien = usuario == null ? "" : " [" + usuario + "]";
        System.out.println("[" + ahora.format(HORA) + "] " + categoria + quien + " " + descripcion);

        if (archivo == null && bd == null) {
            return;
        }
        String texto = descripcion.length() > MAX_DESCRIPCION
                ? descripcion.substring(0, MAX_DESCRIPCION - 3) + "..." : descripcion;
        try {
            ESCRITOR.execute(() -> guardar(ahora, categoria, usuario, quien, texto));
        } catch (RejectedExecutionException e) {
            // la bitacora ya se detuvo (el servidor se esta cerrando)
        }
    }

    /** Registra un error con la excepcion que lo causo. */
    public static void error(String categoria, String descripcion, Throwable causa) {
        registrar(categoria, null, "ERROR: " + descripcion + " (" + causa + ")");
    }

    private static void guardar(LocalDateTime fecha, String categoria, String usuario, String quien, String texto) {
        BufferedWriter w = archivo;
        if (w != null) {
            try {
                w.write(fecha.format(FECHA_HORA) + " " + categoria + quien + " " + texto);
                w.newLine();
                w.flush();
            } catch (IOException e) {
                System.err.println("No se pudo escribir el archivo de log: " + e.getMessage());
            }
        }
        BaseDatos base = bd;
        if (base != null) {
            try (Connection con = base.conectar();
                 PreparedStatement ps = con.prepareStatement(
                         "INSERT INTO log_eventos (fecha, categoria, usuario, descripcion) VALUES (?, ?, ?, ?)")) {
                ps.setObject(1, fecha);
                ps.setString(2, categoria);
                ps.setString(3, usuario);
                ps.setString(4, texto);
                ps.executeUpdate();
                avisoErrorBd = false;
            } catch (SQLException e) {
                if (!avisoErrorBd) {
                    avisoErrorBd = true;
                    System.err.println("No se pudo guardar el log en MySQL: " + e.getMessage());
                }
            }
        }
    }

    /** Termina de escribir lo pendiente y cierra el archivo. Se llama al apagar el servidor. */
    public static synchronized void detener() {
        ESCRITOR.shutdown();
        try {
            ESCRITOR.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        BufferedWriter w = archivo;
        archivo = null;
        if (w != null) {
            try {
                w.close();
            } catch (IOException ignorada) {
                // nada que hacer
            }
        }
    }

    /** Ruta del archivo de log de hoy, o null si no se ha iniciado. */
    public static Path getRutaArchivo() {
        return rutaArchivo;
    }
}
