package chat.servidor.red;

import chat.comun.Mensaje;

/**
 * Lo que hace el servidor cuando llega un tipo de mensaje.
 *
 * Cada modulo registra el suyo en el {@link Enrutador}, por ejemplo:
 * <pre>
 * servidor.getEnrutador().registrar(TipoMensaje.LOGIN, (conexion, mensaje) -&gt; {
 *     // validar usuario y contrasena en la BD...
 *     conexion.identificar(mensaje.get("usuario"));
 *     conexion.responderOk(mensaje);
 * });
 * </pre>
 *
 * Se ejecuta en el hilo del cliente que mando el mensaje. Si lanza una
 * excepcion, el enrutador la registra y le responde ERROR al cliente.
 */
@FunctionalInterface
public interface ManejadorMensaje {

    void manejar(ConexionCliente conexion, Mensaje mensaje) throws Exception;
}
