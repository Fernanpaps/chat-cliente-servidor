# Caso de uso: Registrar una cuenta nueva

**Integrante 3 — Base de datos y registro del servidor** · ELI2116

| Campo | Descripción |
|---|---|
| **Nombre** | Registrar una cuenta nueva |
| **Actor principal** | Usuario nuevo (todavía no tiene cuenta) |
| **Actores secundarios** | Servidor de chat; base de datos MySQL; usuarios que ya tienen sesión iniciada |
| **Clases involucradas** | En el cliente `VentanaLogin`, `VentanaRegistro` y `ConexionServidor`; en `comun` `ReglasCuenta`, `Mensaje` y `TipoMensaje`; en el servidor `ConexionCliente`, `Enrutador`, `ManejadorAcceso`, `Contrasenas`, `UsuarioDAO`, `BaseDatos`, `Bitacora`, `ManejadorPresencia` y `Conexiones`; en el cliente de los demás usuarios `VentanaPrincipal` |

## Descripción
Para usar el chat, cada persona necesita una cuenta con sus credenciales. Desde la ventana de inicio de sesión,
el usuario abre **Crear cuenta nueva** y llena un formulario con su nombre de usuario, su contraseña (dos veces),
una **pregunta de seguridad** y su **respuesta**. La pregunta y la respuesta son la información que el sistema le
pedirá después si olvida su contraseña o si su cuenta se bloquea por tres intentos fallidos.

El cliente revisa los datos antes de enviarlos para avisar rápido de cualquier error, pero **quien decide es el
servidor**: vuelve a validar todo con las mismas reglas (`ReglasCuenta`, que está en el módulo `comun` y la usan
los dos lados). Después convierte la contraseña y la respuesta en un **hash PBKDF2** con una sal aleatoria
(`Contrasenas.hash()`), de modo que en la base de datos **nunca se guarda el texto original**. Por último,
`UsuarioDAO.crear()` inserta la fila en la tabla `usuarios`.

El nombre de usuario es la **llave primaria** de la tabla `usuarios`. Por eso, si alguien intenta registrar un
nombre que ya existe, MySQL rechaza el `INSERT` y el servidor responde con un error sin tocar la cuenta
existente. Como la base usa la intercalación `utf8mb4_unicode_ci`, la comparación no distingue mayúsculas: `Ana`
y `ana` se consideran el mismo usuario.

Cuando la cuenta se crea, el evento queda en la **bitácora** del servidor (consola, ventana del servidor,
archivo `logs/servidor-AAAA-MM-DD.log` y tabla `log_eventos`) y el servidor avisa a todos los usuarios conectados
con `USUARIO_CREADO`, para que la cuenta nueva aparezca al momento en sus listas como **desconectada**.

## Precondiciones
1. El servidor está corriendo y conectado a MySQL (la base `chat` se creó con `bd/esquema.sql`).
2. El cliente ya está conectado al servidor por su socket y muestra la ventana **Iniciar sesión**.
3. El usuario **no** ha iniciado sesión: el registro se hace con la conexión todavía anónima. `REGISTRO` es
   uno de los tres tipos que el `Enrutador` acepta sin sesión (junto con `LOGIN` y `RECUPERAR_ACCESO`).

## Flujo principal
1. En `VentanaLogin` el usuario da clic en **Crear cuenta nueva**; se abre `VentanaRegistro` (ventana modal
   *"Chat - Crear cuenta"*).
2. El usuario escribe su **usuario**, su **contraseña**, la **confirma**, elige una **pregunta de seguridad**
   de la lista (o escribe la suya, porque la lista es editable) y escribe la **respuesta**. Da clic en
   **Crear cuenta**.
3. `VentanaRegistro.crear()` valida los datos en el cliente con `ReglasCuenta.validarUsuario()`,
   `ReglasCuenta.validarContrasena()` y `ReglasCuenta.validarPregunta()`, y revisa que las dos contraseñas
   coincidan.
4. La ventana desactiva el botón, muestra *"Creando cuenta..."* y arma un `Mensaje` de tipo `REGISTRO` con los
   datos `usuario`, `contrasena`, `pregunta` y `respuesta`. Lo envía con `ConexionServidor.peticion(...)`, que le
   agrega un `idPeticion` y lo manda en el hilo `envios-servidor` para no congelar la interfaz.
5. En el servidor, el hilo de la `ConexionCliente` lee el objeto con `readObject()` y se lo pasa a
   `Enrutador.enrutar()`. Como `REGISTRO` está permitido sin sesión, el enrutador llama al manejador registrado
   para ese tipo: `ManejadorAcceso.registro()`.
6. `ManejadorAcceso` quita los espacios sobrantes del usuario y de la pregunta y **vuelve a validar** todo con
   `ReglasCuenta`.
7. Calcula `Contrasenas.hash(contrasena)` y `Contrasenas.hash(ReglasCuenta.normalizarRespuesta(respuesta))`.
   La respuesta se normaliza antes (sin acentos, en minúsculas y sin espacios de más) para que al recuperar el
   acceso no importe cómo se escriba. Cada hash usa PBKDF2 con HMAC-SHA256, 100 000 iteraciones y una sal
   aleatoria de 16 bytes, y se guarda con el formato `pbkdf2$iteraciones$sal$hash`.
8. Llama a `UsuarioDAO.crear(usuario, contrasenaHash, pregunta, respuestaHash)`, que abre una conexión con
   `BaseDatos.conectar()` y ejecuta con un `PreparedStatement`:
   `INSERT INTO usuarios (usuario, contrasena_hash, pregunta_seguridad, respuesta_hash) VALUES (?, ?, ?, ?)`.
   Las demás columnas toman su valor por defecto: `intentos_fallidos = 0`, `bloqueado = FALSE` y
   `creado_en = CURRENT_TIMESTAMP`.
9. `Bitacora.registrar("ACCESO", usuario, "Cuenta creada desde <IP:puerto>")` escribe el evento en la consola
   y en la ventana del servidor al instante y, en el hilo `bitacora`, en el archivo del día y en la tabla
   `log_eventos`.
10. El servidor responde `OK` (con `respuestaA = REGISTRO` y el mismo `idPeticion`) usando
    `ConexionCliente.responderOk()`.
11. `ManejadorAcceso` avisa a sus oyentes de cuenta nueva. `ManejadorPresencia.cuentaNueva()` anota
    *"Aparece en la lista global (cuenta nueva)"* en la bitácora y manda `USUARIO_CREADO {usuario}` a todos los
    conectados con `Conexiones.enviarATodos()`.
12. En el cliente que se registró, `ConexionServidor` empareja la respuesta por su `idPeticion` y la entrega en
    el hilo de Swing: aparece el aviso *"Cuenta ana creada. Ya puedes iniciar sesión."*, se cierra
    `VentanaRegistro` y `VentanaLogin.setUsuario()` deja escrito el nombre de usuario y el cursor en la
    contraseña.
13. En el cliente de cada usuario conectado, `VentanaPrincipal` recibe `USUARIO_CREADO` y agrega la cuenta nueva,
    en orden alfabético, a la sección **Desconectados** de la ventana Usuarios.

## Flujos alternos
- **2a. El usuario cancela:** da clic en **Cancelar** o cierra la ventana; no se envía nada al servidor.
- **3a. Datos inválidos en el cliente:** `VentanaRegistro` muestra el error en rojo y no envía la petición.
  Los mensajes posibles son: *"Escribe un nombre de usuario"*, *"El usuario debe tener entre 3 y 30
  caracteres"*, *"El usuario solo puede tener letras sin acento, números y guion bajo (_)"*, *"Escribe una
  contraseña"*, *"La contraseña debe tener entre 4 y 64 caracteres"*, *"Las contraseñas no coinciden"*,
  *"Escribe una pregunta de seguridad"*, *"La pregunta es demasiado larga"* y *"Escribe la respuesta a tu
  pregunta de seguridad"*.
- **6a. Datos inválidos en el servidor:** si llega una petición que no cumple las reglas, `ManejadorAcceso`
  responde `ERROR` con el mismo texto de `ReglasCuenta` y no toca la base de datos.
- **8a. El usuario ya existe:** el `INSERT` viola la llave primaria de `usuarios`; `UsuarioDAO.crear()` atrapa
  la `SQLIntegrityConstraintViolationException` y regresa `false`. El servidor responde `ERROR` *"El usuario ana
  ya existe, elige otro"*. La ventana lo muestra en rojo, vuelve a activar el botón y el usuario puede elegir otro
  nombre. No se registra nada en la bitácora ni se avisa a nadie.
- **8b. Falla MySQL:** si la base no responde, `UsuarioDAO` lanza la `SQLException`; el `Enrutador` la atrapa, la
  anota en la bitácora (*"Error atendiendo REGISTRO de …"*) y responde `ERROR` *"Error interno del servidor"*.
  El servidor sigue atendiendo a los demás clientes.
- **11a. Falla el aviso a los demás:** si un oyente de cuenta nueva lanza una excepción, la cuenta ya quedó
  creada y el `OK` ya se envió; el error solo se anota con `Bitacora.error()`.
- **12a. Se pierde la conexión antes de la respuesta:** `ConexionServidor` contesta la petición pendiente con
  `ERROR` *"Se perdió la conexión con el servidor"* y la ventana de inicio de sesión avisa que se perdió la
  conexión y cierra el programa.

## Postcondiciones
- Existe una fila nueva en `usuarios` con la contraseña y la respuesta guardadas como hash, la pregunta de
  seguridad en texto, `intentos_fallidos = 0`, `bloqueado = FALSE` y la fecha de creación. La cuenta se conserva
  aunque se reinicie el servidor.
- El evento quedó en la bitácora: consola, ventana del servidor, archivo del día y tabla `log_eventos`.
- Todos los usuarios conectados ven la cuenta nueva en **Desconectados**, sin recargar su ventana.
- El usuario **no** queda con sesión iniciada: regresa a `VentanaLogin` con su nombre ya escrito para entrar.

## Reglas de negocio
| Regla | Dónde está |
|---|---|
| Usuario de 3 a 30 caracteres: solo letras sin acento, números y guion bajo | `ReglasCuenta.validarUsuario()` |
| Contraseña de 4 a 64 caracteres | `ReglasCuenta.validarContrasena()` |
| Pregunta obligatoria (máximo 200 caracteres) y respuesta obligatoria | `ReglasCuenta.validarPregunta()` |
| Las mismas reglas se revisan en el cliente y otra vez en el servidor | `VentanaRegistro.crear()` y `ManejadorAcceso.registro()` |
| El registro se permite sin haber iniciado sesión | `Enrutador.PERMITIDOS_SIN_SESION` |
| Nunca se guarda la contraseña ni la respuesta en texto: solo el hash PBKDF2 con sal | `Contrasenas.hash()` |
| La respuesta se compara sin importar mayúsculas, acentos ni espacios | `ReglasCuenta.normalizarRespuesta()` |
| No puede haber dos cuentas con el mismo nombre (llave primaria) | `usuarios.usuario` y `UsuarioDAO.crear()` |
| Siempre `PreparedStatement` con `?`: el texto del usuario nunca se concatena en el SQL | `UsuarioDAO` |
| Cada cuenta creada queda en el log | `Bitacora.registrar()` → tabla `log_eventos` |
| Una cuenta nueva aparece en las listas de todos como desconectada | `ManejadorPresencia.cuentaNueva()` → `USUARIO_CREADO` |

## Diagrama de caso de uso

```mermaid
flowchart LR
    U([Usuario nuevo])
    S([Servidor de chat])
    BD([MySQL])
    O([Usuarios conectados])
    subgraph Registro de cuenta
        C1((Llenar el formulario<br/>de registro))
        C2((Validar los datos))
        C3((Crear la cuenta))
        C4((Guardar contraseña y<br/>respuesta con hash))
        C5((Rechazar usuario<br/>repetido))
        C6((Registrar el evento<br/>en la bitácora))
        C7((Avisar la cuenta nueva<br/>a los conectados))
    end
    U --- C1
    U --- C3
    C3 --- S
    C3 -. include .-> C2
    C3 -. include .-> C4
    C4 --- BD
    C5 -. extend .-> C3
    C3 -. include .-> C6
    C6 --- BD
    C3 -. include .-> C7
    C7 --- O
```
