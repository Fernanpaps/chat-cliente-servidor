# Caso de uso: Agregar un amigo y mandarle mensajes

## Nombre

Agregar un amigo y mandarle mensajes.

## Actores

- Usuario que envía la invitación.
- Usuario invitado.
- Sistema de chat cliente-servidor.

## Descripción

El usuario selecciona a otra cuenta desde la ventana **Usuarios** (`VentanaPrincipal`) y utiliza la acción **Agregar amigo**. El sistema registra la invitación y la entrega de inmediato si el destinatario está conectado; de lo contrario, la conserva para mostrarla cuando inicie sesión. El destinatario puede aceptar o rechazar la invitación en `VentanaAmigos`. Al aceptarla, ambos usuarios pasan a ser amigos y pueden intercambiar mensajes mediante `VentanaChatAmigo`, incluso si uno de ellos está desconectado. La conversación se guarda permanentemente mientras la amistad exista.

## Precondiciones

1. Ambos usuarios tienen una cuenta registrada.
2. El usuario que envía la invitación inició sesión y tiene abierta `VentanaPrincipal`.
3. Los usuarios no son amigos y no existe una invitación de amistad pendiente entre ellos.

## Flujo principal

1. El usuario selecciona una cuenta en `VentanaPrincipal` y presiona **Agregar amigo**.
2. `GestorAmistades` envía una petición `INVITACION_AMISTAD` mediante `ConexionServidor`.
3. En el servidor, `ManejadorAmistades` valida que el usuario destinatario exista, que no sea el mismo remitente, que no sean amigos y que no haya una invitación pendiente.
4. `AmistadDAO` guarda la invitación con estado `PENDIENTE` en la tabla `invitaciones_amistad`.
5. El servidor responde `OK` al remitente. Si el invitado está conectado, también le envía `INVITACION_AMISTAD`; si no lo está, la invitación permanece guardada.
6. Al iniciar sesión, el invitado solicita `LISTA_AMIGOS`; el servidor incluye las invitaciones pendientes y `VentanaAmigos` las muestra en **Invitaciones recibidas**.
7. El invitado acepta la invitación. `GestorAmistades` envía `RESPUESTA_AMISTAD` y `ManejadorAmistades` solicita a `AmistadDAO` registrar la amistad.
8. El servidor responde `OK` a quien aceptó y notifica `RESPUESTA_AMISTAD` a quien invitó. Ambos usuarios aparecen en las listas de amigos de `VentanaAmigos`.
9. Cualquiera de los amigos abre `VentanaChatAmigo` desde `GestorChatsAmigos`, escribe un texto y lo envía.
10. `ManejadorChatAmigos` comprueba con `AmistadDAO.sonAmigos()` que la relación siga vigente y guarda el mensaje con `MensajeAmigoDAO` en `mensajes_amigos`.
11. El servidor responde `OK`. Si el destinatario está conectado, recibe `MENSAJE_AMIGO`; si está desconectado, el mensaje queda pendiente y se entrega al volver a entrar.

## Flujos alternos

### A1. El destinatario no existe, es el mismo usuario, ya es amigo o hay una invitación pendiente

1. `ManejadorAmistades` detecta una de estas condiciones durante la validación.
2. El servidor responde `ERROR` con la causa correspondiente.
3. No se crea una nueva invitación.

### A2. El invitado rechaza la invitación

1. En `VentanaAmigos`, el invitado selecciona la invitación y presiona **Rechazar**.
2. Se envía `RESPUESTA_AMISTAD` con `aceptar = false`.
3. `AmistadDAO` actualiza el estado de la invitación a `RECHAZADA`.
4. El servidor responde `OK` y notifica el resultado al remitente; no se crea la amistad.

### A3. El destinatario está desconectado

1. La invitación o el mensaje se guarda en MySQL.
2. Cuando el destinatario inicia sesión, solicita `LISTA_AMIGOS` para ver invitaciones y `HISTORIAL_AMIGO` para consultar mensajes pendientes.
3. `GestorChatsAmigos` abre la conversación necesaria y el destinatario puede leer el historial.

### A4. Se elimina a un amigo

1. El usuario selecciona un amigo en `VentanaAmigos` y elige **Eliminar amigo**.
2. `GestorAmistades` envía `ELIMINAR_AMIGO`.
3. `ManejadorAmistades` invoca `AmistadDAO.eliminarAmistad()`.
4. En una misma transacción se elimina la amistad y toda la conversación de la tabla `mensajes_amigos`.
5. El servidor responde `OK`, notifica `ELIMINAR_AMIGO` al otro usuario y sus ventanas de chat se desactivan.

## Postcondiciones

- Si la invitación es aceptada, existe una amistad persistente entre ambas cuentas.
- Los mensajes del chat de amigos se conservan en la base de datos, incluso ante desconexiones o reinicios del servidor.
- Al eliminar una amistad, se elimina también el historial del chat de amigos entre esas dos cuentas.

## Diagrama de caso de uso

```mermaid
flowchart LR
    remitente[Usuario que invita] --> agregar(Agregar amigo desde VentanaPrincipal)
    agregar --> guardarInvitacion[Guardar invitación pendiente]
    guardarInvitacion --> avisar{¿Invitado conectado?}
    avisar -->|Sí| notificar[Notificar INVITACION_AMISTAD]
    avisar -->|No| conservar[Conservar invitación en MySQL]
    invitado[Usuario invitado] --> responder(Aceptar o rechazar en VentanaAmigos)
    conservar --> responder
    notificar --> responder
    responder --> amistad[Crear amistad al aceptar]
    remitente --> chat(Enviar mensaje en VentanaChatAmigo)
    invitado --> chat
    amistad --> chat
    chat --> persistir[Guardar conversación de amigos]
    persistir --> entregar{¿Destinatario conectado?}
    entregar -->|Sí| recibir[Recibir MENSAJE_AMIGO]
    entregar -->|No| pendiente[Entregar al iniciar sesión]
    remitente --> eliminar(Eliminar amigo)
    invitado --> eliminar
    eliminar --> borrar[Borrar amistad y conversación]
```
