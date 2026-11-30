/**
 * Integrante 3 - Registro (log) de TODO lo que pasa en el servidor.
 *
 * Usar {@link chat.servidor.log.Bitacora#registrar(String, String, String)} desde cualquier
 * modulo: sale en la consola, en logs/servidor-AAAA-MM-DD.log y en la tabla log_eventos.
 * Para revisar el log en MySQL:
 * {@code SELECT fecha, categoria, usuario, descripcion FROM log_eventos ORDER BY id DESC LIMIT 100;}
 */
package chat.servidor.log;
