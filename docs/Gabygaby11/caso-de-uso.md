# Caso de uso: Iniciar sesión

## Nombre

Iniciar sesión en la aplicación de chat.

## Actor(es)

- **Actor principal:** usuario con una cuenta registrada.
- **Actores de apoyo:** servidor de chat y base de datos MySQL.

## Descripción

El usuario proporciona su nombre de usuario y contraseña en `VentanaLogin`. El cliente envía una petición `LOGIN` al servidor, donde `ManejadorAcceso.login()` valida la cuenta y compara la contraseña mediante `Contrasenas`. Si la credencial es correcta y no hay otra sesión activa para esa cuenta, el servidor identifica la conexión y responde `OK`. Si la contraseña es incorrecta, el servidor incrementa el contador de intentos; al llegar a tres, bloquea la cuenta. Una cuenta bloqueada puede recuperarse desde `VentanaRecuperar`, contestando la pregunta de seguridad y estableciendo una contraseña nueva.

## Precondiciones

1. El servidor está en ejecución y el cliente mantiene una conexión TCP mediante `ConexionServidor`.
2. Existe una cuenta registrada con el nombre de usuario indicado.
3. Para iniciar sesión, la cuenta no está bloqueada y no tiene otra sesión activa.
4. Para recuperar el acceso, la cuenta tiene una pregunta y una respuesta de seguridad registradas.

## Flujo principal

1. El usuario escribe su nombre y contraseña en `VentanaLogin` y selecciona **Entrar**.
2. `VentanaLogin` valida que ambos campos tengan contenido y crea un mensaje de tipo `LOGIN` con los datos de la cuenta.
3. `ConexionServidor.peticion()` envía la solicitud al servidor y espera la respuesta asociada a la petición.
4. El servidor dirige el mensaje mediante `Enrutador` a `ManejadorAcceso.login()`.
5. `ManejadorAcceso` busca la cuenta con `UsuarioDAO.buscar()`. Si la contraseña coincide con el hash guardado, verificado por `Contrasenas.verificar()`, identifica la conexión.
6. `UsuarioDAO.registrarConexion()` reinicia los intentos fallidos y actualiza la fecha de última conexión.
7. El servidor registra el inicio de sesión en `Bitacora` y responde con `OK`, incluyendo el nombre de usuario.
8. `VentanaLogin` guarda el usuario en `ConexionServidor`, se cierra y ejecuta la acción de entrada que abre la ventana principal.

## Flujos alternos

### A. Contraseña incorrecta antes del tercer intento

1. `Contrasenas.verificar()` determina que la contraseña no coincide.
2. `ManejadorAcceso.login()` llama a `UsuarioDAO.registrarFallo()` para incrementar y consultar el contador.
3. Como el total todavía es menor que `ReglasCuenta.MAX_INTENTOS` (3), el servidor responde `ERROR` con un texto que informa cuántos intentos quedan.
4. `VentanaLogin` borra el campo de contraseña y muestra el aviso. El usuario puede volver a intentarlo.

### B. La cuenta se bloquea al tercer intento fallido

1. Tras el tercer fallo, `UsuarioDAO.registrarFallo()` devuelve un total igual a tres.
2. `ManejadorAcceso.login()` llama a `UsuarioDAO.bloquear()`. El estado de bloqueo y su fecha quedan guardados en la tabla `usuarios`.
3. El servidor registra el bloqueo en `Bitacora` y responde `ERROR` con `motivo=CUENTA_BLOQUEADA`.
4. `VentanaLogin` muestra el aviso y ofrece abrir `VentanaRecuperar`. Los intentos posteriores no permiten entrar mientras la cuenta siga bloqueada.

### C. Recuperar acceso con la pregunta de seguridad

1. El usuario abre **Recuperar acceso** desde `VentanaLogin`, lo que muestra `VentanaRecuperar`.
2. La ventana solicita la pregunta mediante `RECUPERAR_ACCESO` con `paso=pregunta` y el usuario. Si la cuenta existe y tiene pregunta registrada, el servidor devuelve `OK` con la pregunta.
3. El usuario escribe la respuesta y una contraseña nueva. La ventana valida la contraseña con `ReglasCuenta.validarContrasena()` y comprueba que ambas entradas de contraseña coincidan.
4. `VentanaRecuperar` envía `RECUPERAR_ACCESO` con `paso=cambiar`, usuario, respuesta y nueva contraseña.
5. `ManejadorAcceso` verifica la respuesta y, si es correcta, cambia la contraseña usando `Contrasenas.hash()` y `UsuarioDAO.cambiarContrasena()`. Después, `UsuarioDAO.desbloquear()` quita el bloqueo y reinicia el contador.
6. El servidor registra la recuperación en `Bitacora` y devuelve `OK`. `VentanaRecuperar` confirma el cambio y permite regresar al inicio de sesión.
7. Si la pregunta no tiene respuesta correcta, el servidor devuelve `ERROR` y la contraseña y el bloqueo no se modifican.

## Postcondiciones

- **Inicio correcto:** la conexión queda identificada con el usuario, los intentos fallidos se reinician y el cliente puede abrir la ventana principal.
- **Fallo de autenticación:** no se abre la sesión y se informa el resultado; a partir del tercer fallo, la cuenta permanece bloqueada en la base de datos.
- **Recuperación correcta:** la nueva contraseña queda guardada como hash, la cuenta se desbloquea y el contador de fallos vuelve a cero.

## Diagrama de caso de uso

```mermaid
flowchart LR
    usuario["Actor: Usuario"]
    login([Iniciar sesión])
    recuperar([Recuperar acceso])
    pregunta([Contestar pregunta de seguridad])
    cambiar([Cambiar contraseña y desbloquear cuenta])
    aviso([Consultar intentos restantes o bloqueo])

    usuario --> login
    usuario --> recuperar
    recuperar --> pregunta
    pregunta --> cambiar
    login --> aviso
```
