package chat.servidor.red;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Decide que hacer con cada mensaje que llega al servidor.
 *
 * <ol>
 * <li>Si el cliente no ha iniciado sesion, solo acepta LOGIN, REGISTRO y
 *     RECUPERAR_ACCESO.</li>
 * <li>Si ya inicio sesion, el servidor pone el remitente (asi nadie puede
 *     hacerse pasar por otro).</li>
 * <li>Si algun modulo registro un {@link ManejadorMensaje} para ese tipo,
 *     lo usa.</li>
 * <li>Si no, y el mensaje trae destinatario, se lo reenvia tal cual a ese
 *     usuario (o responde ERROR si no esta conectado).</li>
 * </ol>
 *
 * Mientras el integrante 4 no registre su manejador de LOGIN, hay un login
 * de prueba que acepta cualquier usuario sin contrasena.
 */
public class Enrutador {

    private static final Set<TipoMensaje> PERMITIDOS_SIN_SESION =
            EnumSet.of(TipoMensaje.LOGIN, TipoMensaje.REGISTRO, TipoMensaje.RECUPERAR_ACCESO);

    private final Servidor servidor;
    private final Map<TipoMensaje, ManejadorMensaje> manejadores = new ConcurrentHashMap<>();

    Enrutador(Servidor servidor) {
        this.servidor = servidor;
    }

    /** Registra lo que hace el servidor con un tipo de mensaje. Solo uno por tipo. */
    public void registrar(TipoMensaje tipo, ManejadorMensaje manejador) {
        if (manejadores.putIfAbsent(tipo, manejador) != null) {
            throw new IllegalStateException("Ya hay un manejador para " + tipo);
        }
    }

    void enrutar(ConexionCliente conexion, Mensaje mensaje) {
        TipoMensaje tipo = mensaje.getTipo();
        if (tipo == null) {
            Servidor.log("Mensaje sin tipo de " + conexion);
            return;
        }
        Servidor.log("Recibido de " + conexion + ": " + tipo
                + (mensaje.getDestinatario() != null ? " para " + mensaje.getDestinatario() : ""));

        if (!conexion.estaIdentificado() && !PERMITIDOS_SIN_SESION.contains(tipo)) {
            conexion.responderError(mensaje, "Primero inicia sesion");
            return;
        }
        if (conexion.estaIdentificado()) {
            mensaje.setRemitente(conexion.getUsuario());
        }

        try {
            ManejadorMensaje manejador = manejadores.get(tipo);
            if (manejador != null) {
                manejador.manejar(conexion, mensaje);
            } else if (tipo == TipoMensaje.LOGIN) {
                loginDePrueba(conexion, mensaje);
            } else if (mensaje.getDestinatario() != null) {
                reenviar(conexion, mensaje);
            } else {
                conexion.responderError(mensaje, "El servidor todavia no atiende " + tipo);
            }
        } catch (Exception e) {
            Servidor.log("Error atendiendo " + tipo + " de " + conexion + ": " + e);
            conexion.responderError(mensaje, "Error interno del servidor");
        }
    }

    private void reenviar(ConexionCliente origen, Mensaje mensaje) {
        String destino = mensaje.getDestinatario();
        if (servidor.getConexiones().enviarA(destino, mensaje)) {
            Servidor.log("Reenviado " + mensaje.getTipo() + ": " + origen + " -> " + destino);
        } else {
            origen.responderError(mensaje, destino + " no esta conectado");
        }
    }

    /** Login temporal sin contrasena, solo para probar mientras no existe el modulo de acceso. */
    private void loginDePrueba(ConexionCliente conexion, Mensaje mensaje) {
        String usuario = mensaje.get("usuario");
        if (usuario == null || usuario.isBlank()) {
            conexion.responderError(mensaje, "Falta el usuario");
        } else if (conexion.identificar(usuario.trim())) {
            Servidor.log("AVISO: login de prueba sin contrasena para " + usuario.trim());
            conexion.enviar(new Mensaje(TipoMensaje.OK)
                    .put("respuestaA", TipoMensaje.LOGIN.name())
                    .put("usuario", usuario.trim()));
        } else {
            conexion.responderError(mensaje, usuario.trim() + " ya tiene una sesion abierta");
        }
    }
}
