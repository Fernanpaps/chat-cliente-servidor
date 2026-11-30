package chat.servidor.presencia;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import chat.servidor.acceso.ManejadorAcceso;
import chat.servidor.bd.UsuarioDAO;
import chat.servidor.log.Bitacora;
import chat.servidor.red.ConexionCliente;
import chat.servidor.red.Conexiones;
import chat.servidor.red.Servidor;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Lista global de usuarios y presencia (conectado / desconectado).
 *
 * <h2>Protocolo</h2>
 * <ul>
 * <li><b>LISTA_USUARIOS</b> {} → OK {conectados, desconectados} (listas con
 *     {@link Mensaje#getLista}; no incluyen a quien pregunta).</li>
 * <li>Avisos que el servidor manda solo, a todos los demas conectados:
 *     <b>USUARIO_CONECTADO</b> {usuario}, <b>USUARIO_DESCONECTADO</b> {usuario}
 *     <b>USUARIO_CREADO</b> {usuario} (cuenta nueva, aparece como desconectada) y
 *     <b>USUARIO_ELIMINADO</b> {usuario} (borro su cuenta: desaparece de las listas).</li>
 * </ul>
 */
public class ManejadorPresencia {

    private final UsuarioDAO usuarios;
    private Conexiones conexiones;

    public ManejadorPresencia(UsuarioDAO usuarios) {
        this.usuarios = usuarios;
    }

    /** Conecta este modulo al servidor y al modulo de acceso (para enterarse de cuentas nuevas). */
    public void registrarEn(Servidor servidor, ManejadorAcceso acceso) {
        conexiones = servidor.getConexiones();
        servidor.getEnrutador().registrar(TipoMensaje.LISTA_USUARIOS, this::lista);
        servidor.alConectarse(this::conectado);
        servidor.alDesconectarse(this::desconectado);
        acceso.alCrearCuenta(this::cuentaNueva);
        acceso.alEliminarCuenta(this::cuentaEliminada);
    }

    private void cuentaEliminada(String usuario) {
        conexiones.enviarATodos(new Mensaje(TipoMensaje.USUARIO_ELIMINADO).put("usuario", usuario));
    }

    void lista(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        Set<String> enLinea = conexiones.usuariosConectados();
        List<String> conectados = new ArrayList<>();
        List<String> desconectados = new ArrayList<>();
        for (String usuario : usuarios.todos()) {
            if (usuario.equals(yo)) {
                continue;
            }
            (enLinea.contains(usuario) ? conectados : desconectados).add(usuario);
        }
        conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK)
                .putLista("conectados", conectados)
                .putLista("desconectados", desconectados));
    }

    private void conectado(String usuario) {
        Bitacora.registrar("PRESENCIA", usuario, "Ahora está conectado");
        conexiones.enviarATodosExcepto(usuario, new Mensaje(TipoMensaje.USUARIO_CONECTADO).put("usuario", usuario));
    }

    private void desconectado(String usuario) {
        Bitacora.registrar("PRESENCIA", usuario, "Ahora está desconectado");
        conexiones.enviarATodosExcepto(usuario, new Mensaje(TipoMensaje.USUARIO_DESCONECTADO).put("usuario", usuario));
    }

    private void cuentaNueva(String usuario) {
        Bitacora.registrar("PRESENCIA", usuario, "Aparece en la lista global (cuenta nueva)");
        conexiones.enviarATodos(new Mensaje(TipoMensaje.USUARIO_CREADO).put("usuario", usuario));
    }
}
