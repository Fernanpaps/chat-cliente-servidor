/**
 * Integrante 3 - Base de datos: conexion a MySQL y operaciones (DAO) que usan los demas modulos.
 *
 * <ul>
 * <li>{@link chat.servidor.bd.BaseDatos}: se crea una vez en ServidorMain y se le pasa a
 *     cada DAO. Cada operacion abre y cierra su propia conexion.</li>
 * <li>Un DAO por tema: {@link chat.servidor.bd.UsuarioDAO} (cuentas y bloqueo). Los demas
 *     modulos agregan aqui el suyo (AmistadDAO, MensajeAmigoDAO, GrupoDAO, MensajeGrupoDAO)
 *     sobre las tablas que ya estan en bd/esquema.sql.</li>
 * <li>Siempre {@code PreparedStatement} con {@code ?}, nunca concatenar texto del usuario en el SQL.</li>
 * </ul>
 */
package chat.servidor.bd;
