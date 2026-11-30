package chat.servidor.acceso;

import chat.comun.Mensaje;
import chat.comun.ReglasCuenta;
import chat.comun.TipoMensaje;
import chat.servidor.bd.Usuario;
import chat.servidor.bd.UsuarioDAO;
import chat.servidor.log.Bitacora;
import chat.servidor.red.ConexionCliente;
import chat.servidor.red.Servidor;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Acceso y cuentas: LOGIN, REGISTRO, RECUPERAR_ACCESO y LOGOUT.
 *
 * <h2>Protocolo</h2>
 * <ul>
 * <li><b>REGISTRO</b> {usuario, contrasena, pregunta, respuesta} → OK | ERROR.</li>
 * <li><b>LOGIN</b> {usuario, contrasena} → OK {usuario} | ERROR {texto, motivo?}.
 *     Al tercer fallo seguido la cuenta se bloquea en la BD; desde ahi el ERROR
 *     trae {@code motivo = CUENTA_BLOQUEADA} aunque la contrasena sea correcta.</li>
 * <li><b>RECUPERAR_ACCESO</b> {paso=pregunta, usuario} → OK {pregunta} | ERROR.<br>
 *     <b>RECUPERAR_ACCESO</b> {paso=cambiar, usuario, respuesta, contrasena} → OK | ERROR.
 *     Si la respuesta es correcta se cambia la contrasena y se desbloquea la cuenta.</li>
 * <li><b>LOGOUT</b> {} → OK. Termina la sesion; el cliente sigue conectado.</li>
 * <li><b>ELIMINAR_CUENTA</b> {contrasena} → OK | ERROR. Borra la cuenta en cascada.</li>
 * </ul>
 */
public class ManejadorAcceso {

    /** Respuestas de seguridad equivocadas seguidas antes de pausar la recuperacion. */
    private static final int MAX_FALLOS_RECUPERAR = 5;
    private static final Duration PAUSA_RECUPERAR = Duration.ofMinutes(10);

    private final UsuarioDAO usuarios;
    private final List<Consumer<String>> oyentesCuentaNueva = new CopyOnWriteArrayList<>();
    private final List<Consumer<String>> antesDeEliminar = new CopyOnWriteArrayList<>();
    private final List<Consumer<String>> oyentesCuentaEliminada = new CopyOnWriteArrayList<>();
    private final Map<String, FallosRecuperar> fallosRecuperar = new ConcurrentHashMap<>();

    public ManejadorAcceso(UsuarioDAO usuarios) {
        this.usuarios = usuarios;
    }

    /** Conecta este modulo al servidor. */
    public void registrarEn(Servidor servidor) {
        servidor.getEnrutador().registrar(TipoMensaje.LOGIN, this::login);
        servidor.getEnrutador().registrar(TipoMensaje.REGISTRO, this::registro);
        servidor.getEnrutador().registrar(TipoMensaje.RECUPERAR_ACCESO, this::recuperar);
        servidor.getEnrutador().registrar(TipoMensaje.LOGOUT, this::logout);
        servidor.getEnrutador().registrar(TipoMensaje.ELIMINAR_CUENTA, this::eliminarCuenta);
    }

    /** Se llama justo ANTES de borrar una cuenta (por ejemplo, para que el usuario salga de sus grupos). */
    public void antesDeEliminarCuenta(Consumer<String> accion) {
        antesDeEliminar.add(accion);
    }

    /** Se llama DESPUES de borrar una cuenta (por ejemplo, para quitarla de las listas de todos). */
    public void alEliminarCuenta(Consumer<String> oyente) {
        oyentesCuentaEliminada.add(oyente);
    }

    /** Avisa con el nombre de usuario cada vez que se crea una cuenta (lo usa la lista global). */
    public void alCrearCuenta(Consumer<String> oyente) {
        oyentesCuentaNueva.add(oyente);
    }

    // ------------------------------------------------------------ REGISTRO

    void registro(ConexionCliente conexion, Mensaje m) throws SQLException {
        String usuario = limpio(m.get("usuario"));
        String contrasena = m.get("contrasena");
        String pregunta = limpio(m.get("pregunta"));
        String respuesta = m.get("respuesta");

        String error = primero(ReglasCuenta.validarUsuario(usuario),
                ReglasCuenta.validarContrasena(contrasena),
                ReglasCuenta.validarPregunta(pregunta, respuesta));
        if (error != null) {
            conexion.responderError(m, error);
            return;
        }
        boolean creada = usuarios.crear(usuario, Contrasenas.hash(contrasena), pregunta,
                Contrasenas.hash(ReglasCuenta.normalizarRespuesta(respuesta)));
        if (!creada) {
            conexion.responderError(m, "El usuario " + usuario + " ya existe, elige otro");
            return;
        }
        Bitacora.registrar("ACCESO", usuario, "Cuenta creada desde " + conexion.getDireccion());
        conexion.responderOk(m);
        for (Consumer<String> oyente : oyentesCuentaNueva) {
            try {
                oyente.accept(usuario);
            } catch (RuntimeException e) {
                Bitacora.error("ACCESO", "Error avisando cuenta nueva " + usuario, e);
            }
        }
    }

    // ------------------------------------------------------------ LOGIN

    void login(ConexionCliente conexion, Mensaje m) throws SQLException {
        String usuario = limpio(m.get("usuario"));
        String contrasena = m.get("contrasena");
        if (usuario == null || contrasena == null || contrasena.isEmpty()) {
            conexion.responderError(m, "Escribe tu usuario y tu contraseña");
            return;
        }
        if (conexion.estaIdentificado()) {
            conexion.responderError(m, "Ya iniciaste sesión como " + conexion.getUsuario());
            return;
        }

        Optional<Usuario> encontrado = usuarios.buscar(usuario);
        if (encontrado.isEmpty()) {
            Bitacora.registrar("ACCESO", null, "Login con usuario inexistente '" + usuario + "' desde "
                    + conexion.getDireccion());
            conexion.responderError(m, "El usuario " + usuario + " no existe");
            return;
        }
        Usuario cuenta = encontrado.get();
        usuario = cuenta.usuario();

        if (cuenta.bloqueado()) {
            Bitacora.registrar("ACCESO", usuario, "Intento de login con la cuenta bloqueada");
            conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.ERROR)
                    .put("motivo", TipoMensaje.CUENTA_BLOQUEADA.name())
                    .put("texto", "Tu cuenta está bloqueada por " + ReglasCuenta.MAX_INTENTOS
                            + " intentos fallidos. Usa \"Recuperar acceso\"."));
            return;
        }

        if (!Contrasenas.verificar(contrasena, cuenta.contrasenaHash())) {
            int fallos = usuarios.registrarFallo(usuario);
            if (fallos >= ReglasCuenta.MAX_INTENTOS) {
                usuarios.bloquear(usuario);
                Bitacora.registrar("ACCESO", usuario, "Cuenta BLOQUEADA tras " + fallos + " intentos fallidos");
                conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.ERROR)
                        .put("motivo", TipoMensaje.CUENTA_BLOQUEADA.name())
                        .put("texto", "Contraseña incorrecta. Tu cuenta quedó bloqueada por "
                                + ReglasCuenta.MAX_INTENTOS + " intentos fallidos. Usa \"Recuperar acceso\"."));
            } else {
                int quedan = ReglasCuenta.MAX_INTENTOS - fallos;
                Bitacora.registrar("ACCESO", usuario, "Contraseña incorrecta (intento " + fallos + " de "
                        + ReglasCuenta.MAX_INTENTOS + ")");
                conexion.responderError(m, "Contraseña incorrecta. Te queda" + (quedan == 1 ? "" : "n") + " "
                        + quedan + " intento" + (quedan == 1 ? "" : "s") + ".");
            }
            return;
        }

        if (!conexion.identificar(usuario)) {
            Bitacora.registrar("ACCESO", usuario, "Login rechazado: ya tiene una sesión abierta");
            conexion.responderError(m, usuario + " ya tiene una sesión abierta en otra computadora");
            return;
        }
        usuarios.registrarConexion(usuario);
        Bitacora.registrar("ACCESO", usuario, "Inicio de sesión correcto");
        conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK).put("usuario", usuario));
    }

    // ------------------------------------------------------------ RECUPERAR

    void recuperar(ConexionCliente conexion, Mensaje m) throws SQLException {
        String usuario = limpio(m.get("usuario"));
        if (usuario == null) {
            conexion.responderError(m, "Escribe tu usuario");
            return;
        }
        Optional<Usuario> encontrado = usuarios.buscar(usuario);
        if (encontrado.isEmpty()) {
            conexion.responderError(m, "El usuario " + usuario + " no existe");
            return;
        }
        Usuario cuenta = encontrado.get();
        if (cuenta.preguntaSeguridad() == null || cuenta.respuestaHash() == null) {
            conexion.responderError(m, "Esta cuenta no tiene pregunta de seguridad");
            return;
        }

        if (!"cambiar".equals(m.get("paso"))) {
            conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK).put("pregunta", cuenta.preguntaSeguridad()));
            return;
        }

        FallosRecuperar fallos = fallosRecuperar.get(cuenta.usuario());
        if (fallos != null && fallos.pausadoHasta != null && Instant.now().isBefore(fallos.pausadoHasta)) {
            conexion.responderError(m, "Demasiadas respuestas incorrectas. Intenta de nuevo en unos minutos.");
            return;
        }
        String nueva = m.get("contrasena");
        String error = ReglasCuenta.validarContrasena(nueva);
        if (error != null) {
            conexion.responderError(m, error);
            return;
        }
        String respuesta = m.get("respuesta") == null ? "" : ReglasCuenta.normalizarRespuesta(m.get("respuesta"));
        if (!Contrasenas.verificar(respuesta, cuenta.respuestaHash())) {
            FallosRecuperar f = fallosRecuperar.computeIfAbsent(cuenta.usuario(), k -> new FallosRecuperar());
            synchronized (f) {
                f.seguidos++;
                if (f.seguidos >= MAX_FALLOS_RECUPERAR) {
                    f.pausadoHasta = Instant.now().plus(PAUSA_RECUPERAR);
                    f.seguidos = 0;
                }
            }
            Bitacora.registrar("ACCESO", cuenta.usuario(), "Respuesta de seguridad incorrecta al recuperar acceso");
            conexion.responderError(m, "La respuesta de seguridad no es correcta");
            return;
        }

        fallosRecuperar.remove(cuenta.usuario());
        usuarios.cambiarContrasena(cuenta.usuario(), Contrasenas.hash(nueva));
        usuarios.desbloquear(cuenta.usuario());
        Bitacora.registrar("ACCESO", cuenta.usuario(), "Acceso recuperado: contraseña cambiada"
                + (cuenta.bloqueado() ? " y cuenta desbloqueada" : ""));
        conexion.responderOk(m);
    }

    // ------------------------------------------------------------ LOGOUT

    void logout(ConexionCliente conexion, Mensaje m) {
        String usuario = conexion.getUsuario();
        conexion.cerrarSesion();
        Bitacora.registrar("ACCESO", usuario, "Cerró sesión");
        conexion.responderOk(m);
    }

    // ------------------------------------------------------------ ELIMINAR CUENTA

    /**
     * ELIMINAR_CUENTA {contrasena}: borra la cuenta en cascada (amistades,
     * mensajes, invitaciones, grupos) y cierra la sesion.
     */
    void eliminarCuenta(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        Optional<Usuario> cuenta = usuarios.buscar(yo);
        if (cuenta.isEmpty() || !Contrasenas.verificar(m.get("contrasena"), cuenta.get().contrasenaHash())) {
            conexion.responderError(m, "La contraseña no es correcta");
            return;
        }
        for (Consumer<String> accion : antesDeEliminar) {
            accion.accept(yo);
        }
        conexion.cerrarSesion();   // se desconecta: se borran sus chats temporales y todos lo ven desconectado
        usuarios.eliminar(yo);
        Bitacora.registrar("ACCESO", yo, "Eliminó su cuenta (se borraron en cascada sus amistades, mensajes,"
                + " invitaciones y su lugar en los grupos)");
        for (Consumer<String> oyente : oyentesCuentaEliminada) {
            try {
                oyente.accept(yo);
            } catch (RuntimeException e) {
                Bitacora.error("ACCESO", "Error avisando cuenta eliminada " + yo, e);
            }
        }
        conexion.responderOk(m);
    }

    // ------------------------------------------------------------ utilidades

    private static String limpio(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    private static String primero(String... errores) {
        for (String e : errores) {
            if (e != null) {
                return e;
            }
        }
        return null;
    }

    private static final class FallosRecuperar {
        int seguidos;
        Instant pausadoHasta;
    }
}
