# Caso de uso: Iniciar sesión, bloqueo por intentos fallidos y recuperar el acceso

**Integrante 4 — Acceso y cuentas** · ElliotOnGod

| Campo | Descripción |
|---|---|
| **Nombre** | Iniciar sesión (con bloqueo de cuenta y recuperación del acceso) |
| **Actor principal** | Usuario del cliente de chat |
| **Actor secundario** | Servidor de chat (y la base de datos MySQL, a la que solo entra el servidor) |
| **Clases involucradas** | En el cliente `VentanaLogin`, `VentanaRecuperar`, `Formulario` y `ConexionServidor`; en `comun` `ReglasCuenta`, `Mensaje` y `TipoMensaje`; en el servidor `Enrutador`, `ManejadorAcceso`, `Contrasenas`, `UsuarioDAO`, `Usuario` y `Bitacora` |

## Descripción
El usuario escribe su usuario y contraseña en la ventana **Iniciar sesión**. El cliente no revisa la
contraseña: la manda al servidor en un mensaje `LOGIN` y el servidor la compara contra el **hash** guardado
en MySQL. Las contraseñas nunca se guardan en texto plano. Se guardan como PBKDF2 con una sal aleatoria
por cuenta (`pbkdf2$iteraciones$sal$hash`).

Cada contraseña incorrecta suma un intento en la columna `intentos_fallidos` de la tabla `usuarios`. Al
**tercer intento fallido seguido** (`ReglasCuenta.MAX_INTENTOS = 3`) la cuenta queda **bloqueada en la base
de datos**: `bloqueado = TRUE` y la fecha en `fecha_bloqueo`. Como el bloqueo está en la BD y no en
memoria, sigue aunque se reinicie el servidor. Desde ese momento no se puede entrar, ni siquiera con la
contraseña correcta.

Para volver a entrar el usuario usa **Recuperar acceso**. Contesta la pregunta de seguridad que eligió al
registrarse y escribe una contraseña nueva. Si la respuesta es correcta, el servidor cambia la contraseña,
pone los intentos en 0 y **desbloquea la cuenta**. La respuesta se compara sin importar mayúsculas, acentos
ni espacios de más (`ReglasCuenta.normalizarRespuesta`), y también se guarda como hash.

## Precondiciones
1. El cliente ya está conectado al servidor (caso de uso del integrante 2).
2. El usuario ya tiene una cuenta registrada con una pregunta de seguridad (caso de uso del integrante 3).
3. El servidor tiene conexión con MySQL.

## Flujo principal (inicio de sesión correcto)
1. El usuario abre el cliente y ve la ventana **Iniciar sesión** (`VentanaLogin`).
2. Escribe su usuario y contraseña y presiona **Entrar** (o Enter).
3. `VentanaLogin` revisa que los dos campos tengan algo, desactiva los campos y manda
   `LOGIN {usuario, contrasena}` con `ConexionServidor.peticion(...)`. La ventana no se congela.
4. El `Enrutador` del servidor manda el mensaje a `ManejadorAcceso.login()`.
5. `ManejadorAcceso` busca la cuenta con `UsuarioDAO.buscar()` (`SELECT * FROM usuarios WHERE usuario = ?`).
6. Revisa que la cuenta **no esté bloqueada**.
7. Verifica la contraseña con `Contrasenas.verificar()`: calcula el PBKDF2 con la sal guardada y lo compara
   con el hash.
8. Asocia la conexión con el usuario (`ConexionCliente.identificar()`). Así se evita que la misma cuenta
   esté abierta en dos computadoras.
9. `UsuarioDAO.registrarConexion()` pone `intentos_fallidos = 0` y guarda la `ultima_conexion`.
10. La `Bitacora` registra *"Inicio de sesión correcto"* y el servidor responde `OK {usuario}`.
11. El cliente cierra el login y abre las ventanas de la sesión (Usuarios, Amigos y Grupos). Los demás
    usuarios ven que se conectó.

## Flujos alternos
- **3a. Campos vacíos:** el cliente muestra *"Escribe tu usuario y tu contraseña"* sin mandar nada al servidor.
- **5a. El usuario no existe:** el servidor responde `ERROR` *"El usuario X no existe"* y lo anota en el log.
- **6a. La cuenta está bloqueada:** el servidor responde `ERROR` con `motivo = CUENTA_BLOQUEADA`, aunque la
  contraseña sea correcta. El cliente muestra el texto y pregunta *"¿Quieres recuperar el acceso ahora?"*.
  Si el usuario dice que sí, se abre **Recuperar acceso** (flujo 7c).
- **7a. Contraseña incorrecta (1er o 2do intento):** `UsuarioDAO.registrarFallo()` suma 1 a
  `intentos_fallidos` y regresa el total. El servidor responde *"Contraseña incorrecta. Te quedan N intentos."*,
  el cliente borra el campo de contraseña y el usuario puede volver a intentar.
- **7b. Contraseña incorrecta (3er intento):** el servidor llama a `UsuarioDAO.bloquear()`
  (`bloqueado = TRUE, fecha_bloqueo = NOW()`), anota *"Cuenta BLOQUEADA tras 3 intentos fallidos"* en el log
  y responde `ERROR` con `motivo = CUENTA_BLOQUEADA`. El cliente ofrece recuperar el acceso.
- **7c. Recuperar el acceso:**
  1. En `VentanaRecuperar` el usuario escribe su usuario y presiona **Ver mi pregunta**.
     Se manda `RECUPERAR_ACCESO {paso = pregunta, usuario}` y el servidor responde con la pregunta.
  2. El usuario escribe la respuesta, la contraseña nueva y su confirmación. El cliente revisa que la
     contraseña cumpla las reglas (4 a 64 caracteres) y que las dos coincidan.
  3. Se manda `RECUPERAR_ACCESO {paso = cambiar, usuario, respuesta, contrasena}`.
  4. El servidor normaliza la respuesta y la compara con `respuesta_hash`. Si es correcta, guarda el hash
     de la contraseña nueva (`cambiarContrasena`) y desbloquea la cuenta (`desbloquear`: `bloqueado = FALSE`,
     `intentos_fallidos = 0`, `fecha_bloqueo = NULL`).
  5. El cliente muestra *"Listo. Tu contraseña cambió y tu cuenta está desbloqueada"*, regresa al login con
     el usuario ya escrito y el usuario entra con la contraseña nueva (flujo principal).
- **7c-a. Respuesta de seguridad incorrecta:** el servidor responde *"La respuesta de seguridad no es
  correcta"*. Tras 5 respuestas incorrectas seguidas pausa la recuperación de esa cuenta 10 minutos, para
  que nadie pueda adivinar la respuesta probando muchas veces.
- **8a. La cuenta ya tiene una sesión abierta en otra computadora:** el servidor responde `ERROR`
  *"X ya tiene una sesión abierta en otra computadora"*.
- **11a. Cerrar sesión:** el usuario presiona **Cerrar sesión**. Se manda `LOGOUT`, el servidor quita la
  identificación de la conexión y el cliente regresa al login sin desconectarse del servidor.

## Postcondiciones
- **Login correcto:** la conexión queda identificada con el usuario, `intentos_fallidos = 0` y
  `ultima_conexion` actualizada en la BD. Todos los clientes lo ven como conectado.
- **3 fallos:** la cuenta queda bloqueada en la BD (`bloqueado = TRUE`, `fecha_bloqueo`) y sigue así aunque
  se reinicie el servidor, hasta que se recupere el acceso.
- **Acceso recuperado:** la contraseña nueva está guardada como hash y la cuenta está desbloqueada.
- Cada intento (correcto, fallido, bloqueo, recuperación) queda registrado en el log del servidor
  (archivo, consola, ventana del servidor y tabla `log_eventos`).

## Reglas de negocio
| Regla | Dónde está |
|---|---|
| 3 intentos fallidos seguidos bloquean la cuenta | `ReglasCuenta.MAX_INTENTOS`, `ManejadorAcceso.login()` |
| El bloqueo se guarda en la BD, no en memoria | `UsuarioDAO.bloquear()`, columnas `bloqueado` y `fecha_bloqueo` |
| Un login correcto reinicia el contador | `UsuarioDAO.registrarConexion()` |
| Contraseña y respuesta de seguridad se guardan como hash PBKDF2 con sal | `Contrasenas.hash()` / `verificar()` |
| La respuesta no distingue mayúsculas, acentos ni espacios | `ReglasCuenta.normalizarRespuesta()` |
| Recuperar el acceso cambia la contraseña y desbloquea | `ManejadorAcceso.recuperar()` |
| Una cuenta solo puede tener una sesión abierta | `ConexionCliente.identificar()` |

## Diagrama de caso de uso

```mermaid
flowchart LR
    U([Usuario])
    S([Servidor de chat])
    subgraph Cliente de chat
        C1((Iniciar sesión))
        C2((Verificar contraseña))
        C3((Bloquear cuenta<br/>al 3er fallo))
        C4((Recuperar acceso))
        C5((Contestar pregunta<br/>de seguridad))
        C6((Cerrar sesión))
    end
    U --- C1
    U --- C4
    U --- C6
    C1 -. include .-> C2
    C3 -. extend .-> C2
    C4 -. include .-> C5
    C4 -. extend .-> C1
    C1 --- S
    C4 --- S
    C6 --- S
```
