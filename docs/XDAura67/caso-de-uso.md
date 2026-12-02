# Caso de uso: Mandar un mensaje a un grupo y leer su historial

**Integrante 10 — Chat de Grupos** · XDAura67

| Campo | Descripción |
|---|---|
| **Nombre** | Mandar un mensaje a un grupo y leer su historial |
| **Actor principal** | Miembro del grupo (quien escribe o abre el chat) |
| **Actores secundarios** | Servidor de chat; los demás miembros del grupo |
| **Clases involucradas** | En el cliente `VentanaGrupos`, `GestorChatsGrupos`, `VentanaChatGrupo`, `PanelConversacion` y `ConexionServidor`; en `comun` `Mensaje` y `TipoMensaje`; en el servidor `ConexionCliente`, `Enrutador`, `ManejadorChatGrupos`, `Conexiones`, `GrupoDAO`, `MensajeGrupoDAO` y `Bitacora`; en MySQL las tablas `grupos`, `miembros_grupo`, `invitaciones_grupo` y `mensajes_grupo` |

## Descripción
Un miembro de un grupo abre el chat del grupo desde la ventana **Grupos**, lee todo lo que se ha escrito y
manda un mensaje nuevo. Igual que en el resto del sistema, el mensaje **no viaja directo a los demás
miembros**: llega al servidor, el servidor revisa que quien escribe sea miembro, lo guarda en la base de
datos y después lo reenvía a cada miembro que esté conectado.

A diferencia del Chat de Usuarios (que vive en memoria y se pierde al cerrar sesión), los mensajes del
Chat de Grupos **siempre se guardan** en la tabla `mensajes_grupo`. Por eso:

- Quien entra después al grupo (acepta su invitación más tarde) **ve todos los mensajes anteriores**, porque
  al abrir el chat el servidor le manda el historial completo desde la BD.
- Los miembros desconectados no reciben el mensaje en vivo, pero lo leen la próxima vez que abran el chat.
- Los mensajes solo se borran cuando se elimina el grupo: la llave foránea `fk_msg_grupo_grupo` tiene
  `ON DELETE CASCADE`.

Solo los **miembros** pueden leer y escribir. Un usuario con la invitación **pendiente** todavía no es
miembro (está en `invitaciones_grupo`, no en `miembros_grupo`), así que el servidor le niega el chat hasta
que acepte. El **dueño** es miembro desde que crea el grupo, por lo que puede escribir aunque nadie haya
aceptado todavía.

## Precondiciones
1. El servidor está corriendo y conectado a MySQL.
2. El actor inició sesión y su cliente está conectado al servidor.
3. El grupo existe y el actor está en `miembros_grupo` de ese grupo (es el dueño o ya aceptó la invitación).
4. El grupo aparece en la lista **Mis grupos** de la ventana Grupos del actor.

## Flujo principal

**Abrir el chat y leer el historial**
1. El actor selecciona el grupo en **Mis grupos** y presiona **Abrir chat** (o da doble clic sobre el grupo).
2. `VentanaGrupos` llama a `GestorChatsGrupos.abrir(grupo, nombre)`, que crea una `VentanaChatGrupo` (o trae
   al frente la que ya estaba abierta) y ejecuta `cargarHistorial()`.
3. `VentanaChatGrupo` manda con `ConexionServidor.peticion(...)` un `Mensaje` de tipo `HISTORIAL_GRUPO` con el
   dato `grupo` (el id).
4. En el servidor, la `ConexionCliente` del actor lee el objeto y lo pasa al `Enrutador`, que revisa que haya
   sesión, pone el remitente y lo entrega a `ManejadorChatGrupos.historial()`.
5. `ManejadorChatGrupos` busca el grupo con `GrupoDAO.buscar()` y revisa que el actor sea miembro con
   `GrupoDAO.esMiembro()`.
6. Obtiene la lista de miembros con `GrupoDAO.miembros()` y los mensajes con
   `MensajeGrupoDAO.historial(grupo, 2000)` (los últimos 2000, del más viejo al más nuevo).
7. El servidor responde `OK {grupo, nombre, dueno, miembros}` con todos los mensajes dentro.
8. `VentanaChatGrupo` actualiza el encabezado (nombre, dueño y miembros) y muestra la conversación completa.
   Si no hay mensajes, muestra el aviso *"Aún no hay mensajes. Todo lo que se escriba aquí se guarda, y quien
   entre después podrá leerlo"*.

**Mandar un mensaje**

9. El actor escribe el texto y presiona **Enviar**.
10. `VentanaChatGrupo.enviar()` manda una petición `MENSAJE_GRUPO {grupo, texto}`.
11. El `Enrutador` la entrega a `ManejadorChatGrupos.mensaje()`, que valida que el texto no esté vacío ni pase
    de 2000 caracteres y que el actor siga siendo miembro (`GrupoDAO.esMiembro()`).
12. `MensajeGrupoDAO.guardar()` inserta el mensaje en `mensajes_grupo` y regresa la fecha que puso MySQL.
13. El servidor recorre `GrupoDAO.miembros()` y, para cada miembro distinto del actor, llama a
    `Conexiones.enviarA(miembro, aviso)`. Solo se entrega a los que están conectados; los demás lo leerán en
    el historial.
14. La `Bitacora` registra *"En 'grupo': texto (entregado a N conectado(s))"* con la categoría `CHAT_GRUPOS`.
15. El servidor responde `OK {fecha}` y la ventana del actor muestra el mensaje con la hora del servidor.
16. En el cliente de cada miembro conectado, `GestorChatsGrupos` recibe el `MENSAJE_GRUPO`: si tiene abierto el
    chat de ese grupo, el mensaje aparece ahí; si no, la ventana se abre sola con el historial (que ya incluye
    el mensaje) y llega un aviso a **Notificaciones**: *"Mensaje en el grupo '…' de …"*.

## Flujos alternos
- **1a. El actor solo tiene la invitación pendiente:** el grupo no aparece en **Mis grupos** sino en
  **Invitaciones a grupos**, así que no puede abrir el chat. Si de todos modos llega una petición, en el paso 5
  `GrupoDAO.tieneInvitacionPendiente()` es verdadero y el servidor responde `ERROR` *"No eres miembro de ese
  grupo: primero acepta la invitación"*. Para entrar debe presionar **Aceptar** en la ventana Grupos o
  **Aceptar invitación** en el chat de amigos.
- **5a. El grupo ya no existe:** el servidor responde `ERROR` *"Ese grupo ya no existe"*; la ventana muestra el
  error en rojo y desactiva el campo de texto.
- **5b. El actor ya no es miembro (salió o lo sacaron):** el servidor responde `ERROR` *"No eres miembro de ese
  grupo"* y la ventana se desactiva.
- **8a. Integrante nuevo:** si el actor acaba de aceptar la invitación, en el paso 6 recibe **todos** los
  mensajes que se escribieron antes de que entrara, porque el historial se lee de la BD sin importar la
  fecha en que se unió.
- **11a. Mensaje vacío o muy largo:** el servidor responde `ERROR` *"El mensaje está vacío"* o *"El mensaje es
  muy largo (máximo 2000 caracteres)"* y la ventana muestra *No se envió "…": …*.
- **13a. Nadie más ha aceptado:** si el dueño es el único miembro, el mensaje se guarda igual y se entrega a 0
  conectados; quienes acepten después lo leerán en el historial.
- **13b. Un miembro está desconectado:** `Conexiones.enviarA()` regresa `false` para él; el mensaje ya está en la
  BD y lo verá al abrir el chat la próxima vez.
- **16a. El grupo cambia mientras el chat está abierto:** cuando el grupo se renombra o cambian sus miembros,
  `GestorChatsGrupos.revisarGrupos()` actualiza el encabezado. Si el grupo se elimina o sacan al actor, la
  ventana muestra *"El grupo '…' ya no existe o ya no eres miembro"* y deja de permitir escribir.
- **Error inesperado en el servidor:** el `Enrutador` atrapa la excepción, la anota en el log y responde
  `ERROR` *"Error interno del servidor"*.

## Postcondiciones
- El mensaje quedó guardado en `mensajes_grupo` con su fecha y su remitente.
- Los miembros conectados lo recibieron en tiempo real; los desconectados y los que entren después lo verán en
  el historial.
- El envío quedó registrado en la `Bitacora` (consola, archivo, ventana del servidor y tabla `log_eventos`).
- Los mensajes se conservan hasta que se elimine el grupo (por el dueño, o porque quedaron menos de 3
  integrantes).

## Reglas de negocio
| Regla | Dónde está |
|---|---|
| Solo los miembros leen y escriben; con invitación pendiente todavía no | `ManejadorChatGrupos.grupoDelMiembro()`, `GrupoDAO.esMiembro()` |
| El dueño puede escribir aunque nadie haya aceptado | `GrupoDAO.crear()` lo agrega como miembro al crear el grupo |
| Los mensajes del grupo siempre se guardan en la BD | `MensajeGrupoDAO.guardar()`, tabla `mensajes_grupo` |
| Quien entra después ve todo el historial | `ManejadorChatGrupos.historial()`, `MensajeGrupoDAO.historial()` |
| Los mensajes se borran solo al eliminar el grupo | `ON DELETE CASCADE` en `fk_msg_grupo_grupo` |
| Máximo 2000 caracteres por mensaje y 2000 mensajes por historial | `ManejadorChatGrupos.MAX_TEXTO` y `MAX_HISTORIAL` |
| El remitente lo pone el servidor | `Enrutador.enrutar()` |
| Se reenvía solo a los miembros conectados | `Conexiones.enviarA()` |

## Diagrama de caso de uso

```mermaid
flowchart LR
    M([Miembro del grupo])
    D([Dueño del grupo])
    I([Usuario con invitación pendiente])
    O([Otros miembros])
    S([Servidor de chat])
    subgraph Chat de Grupos
        C1((Abrir el chat<br/>del grupo))
        C2((Leer el historial<br/>completo))
        C3((Mandar mensaje<br/>al grupo))
        C4((Validar que<br/>sea miembro))
        C5((Guardar mensaje<br/>en la BD))
        C6((Reenviar a los<br/>miembros conectados))
        C7((Rechazar: primero<br/>acepta la invitación))
    end
    D -. es un .-> M
    M --- C1
    C1 -. include .-> C2
    M --- C3
    C2 -. include .-> C4
    C3 -. include .-> C4
    C3 -. include .-> C5
    C3 -. include .-> C6
    C6 --- O
    I --- C1
    C7 -. extend .-> C4
    C4 --- S
    C5 --- S
```
