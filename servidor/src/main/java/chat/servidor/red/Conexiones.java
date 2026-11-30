package chat.servidor.red;

import chat.comun.Mensaje;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Quien esta conectado ahora mismo: relaciona cada usuario que ya inicio
 * sesion con su conexion. Lo usan los demas modulos para saber si alguien
 * esta en linea y para mandarle mensajes.
 *
 * Es seguro usarla desde varios hilos a la vez.
 */
public class Conexiones {

    private final Map<String, ConexionCliente> porUsuario = new ConcurrentHashMap<>();

    /** Devuelve false si ese usuario ya tenia una sesion abierta. */
    boolean registrar(String usuario, ConexionCliente conexion) {
        return porUsuario.putIfAbsent(usuario, conexion) == null;
    }

    void quitar(String usuario, ConexionCliente conexion) {
        porUsuario.remove(usuario, conexion);
    }

    public boolean estaConectado(String usuario) {
        return usuario != null && porUsuario.containsKey(usuario);
    }

    /** Copia ordenada de los usuarios conectados. */
    public Set<String> usuariosConectados() {
        return new TreeSet<>(porUsuario.keySet());
    }

    public ConexionCliente obtener(String usuario) {
        return usuario == null ? null : porUsuario.get(usuario);
    }

    /**
     * Manda un mensaje a un usuario conectado.
     *
     * @return false si no esta conectado o si fallo el envio
     */
    public boolean enviarA(String usuario, Mensaje mensaje) {
        ConexionCliente conexion = obtener(usuario);
        return conexion != null && conexion.enviar(mensaje);
    }

    /** Manda un mensaje a todos los usuarios conectados. */
    public void enviarATodos(Mensaje mensaje) {
        enviarATodosExcepto(null, mensaje);
    }

    /** Manda un mensaje a todos los conectados menos a {@code excepto}. */
    public void enviarATodosExcepto(String excepto, Mensaje mensaje) {
        for (Map.Entry<String, ConexionCliente> e : porUsuario.entrySet()) {
            if (!e.getKey().equals(excepto)) {
                e.getValue().enviar(mensaje);
            }
        }
    }
}
