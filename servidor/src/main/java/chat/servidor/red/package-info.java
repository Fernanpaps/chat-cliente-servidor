/**
 * Integrante 1 - Servidor y comunicacion: aceptar clientes, identificar conexiones y enrutar mensajes.
 *
 * <h2>Como lo usan los demas modulos</h2>
 * <ul>
 * <li><b>Atender un tipo de mensaje:</b>
 *     {@code servidor.getEnrutador().registrar(TipoMensaje.X, (conexion, mensaje) -> ...)}.
 *     Un solo manejador por tipo. Si un tipo no tiene manejador y el mensaje
 *     trae destinatario, el servidor se lo reenvia tal cual a ese usuario.</li>
 * <li><b>Login:</b> cuando la contrasena es correcta, llamar a
 *     {@code conexion.identificar(usuario)} (devuelve false si ya estaba
 *     conectado). Para LOGOUT, {@code conexion.cerrarSesion()}.</li>
 * <li><b>Saber quien esta en linea y mandarle algo:</b>
 *     {@code servidor.getConexiones()} → {@code estaConectado}, {@code enviarA},
 *     {@code enviarATodos}, {@code usuariosConectados}.</li>
 * <li><b>Enterarse de quien entra o sale:</b>
 *     {@code servidor.alConectarse(...)} y {@code servidor.alDesconectarse(...)}.</li>
 * <li><b>Responder:</b> {@code conexion.responderOk(peticion)} y
 *     {@code conexion.responderError(peticion, "texto")}. Llevan el dato
 *     {@code "respuestaA"} con el tipo de la peticion y regresan el
 *     {@code "idPeticion"} que mando el cliente. Para agregar datos a la
 *     respuesta: {@code ConexionCliente.respuesta(peticion, TipoMensaje.OK).put(...)}.</li>
 * </ul>
 *
 * El servidor siempre pone el remitente de los mensajes de un usuario con
 * sesion, asi que el cliente no necesita llenarlo.
 */
package chat.servidor.red;
