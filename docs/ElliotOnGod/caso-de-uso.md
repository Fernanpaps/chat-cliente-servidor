# Caso de uso: Enviar un mensaje a un usuario conectado

**Integrante 1 — Servidor y comunicación** · ElliotOnGod

| Campo | Descripción |
|---|---|
| **Nombre** | Enviar un mensaje a un usuario conectado |
| **Actor principal** | Usuario A (quien escribe) |
| **Actores secundarios** | Servidor de chat; Usuario B (quien recibe) |
| **Clases involucradas** | En el servidor `Servidor`, `ConexionCliente`, `Conexiones`, `Enrutador`, `ManejadorMensaje`, `ManejadorChatUsuarios` y `Bitacora`; en `comun` `Mensaje` y `TipoMensaje`; en el cliente `ConexionServidor`, `VentanaPrincipal`, `GestorChatsUsuarios` y `VentanaChatUsuario` |

## Descripción
El usuario A elige a un usuario **conectado** en la ventana Usuarios y le escribe un mensaje. El mensaje
**nunca va directo de la computadora de A a la de B**: viaja por el socket de A hasta el servidor, el
servidor lo revisa, lo guarda y lo reenvía por el socket de B. Esta es la idea central del modelo
cliente-servidor del proyecto: todo pasa por el servidor.

El servidor es un `ServerSocket` en el puerto 5000 que atiende a muchos clientes a la vez: por cada cliente
que se conecta crea una `ConexionCliente` que corre en **su propio hilo**. Cada mensaje es un objeto
`Mensaje` (con su `TipoMensaje`, remitente, destinatario, fecha y datos) que viaja serializado por
`ObjectOutputStream` / `ObjectInputStream`.

Cuando llega un mensaje, el `Enrutador` decide qué hacer con él: si el cliente no ha iniciado sesión lo
rechaza, **pone el remitente él mismo** (así nadie puede hacerse pasar por otro) y lo pasa al módulo que
atiende ese tipo; en este caso `ManejadorChatUsuarios`. `Conexiones` sabe qué conexión le corresponde a
cada usuario conectado y por ahí se entrega el mensaje a B.

Este chat es **temporal**: la conversación se guarda solo en la memoria del servidor (no en la BD) y se
borra cuando cualquiera de los dos se desconecta. No tiene nada que ver con el Chat de Amigos, que sí se
guarda.

## Precondiciones
1. El servidor está corriendo y escuchando en el puerto 5000.
2. A y B están conectados al servidor y ya iniciaron sesión.
3. B aparece en la sección **Conectados** de la ventana Usuarios de A.

## Flujo principal
1. A selecciona a B en la lista de **Conectados** y presiona **Enviar mensaje** (o da doble clic).
2. `GestorChatsUsuarios.abrir("B")` abre la ventana de chat con B y pide la conversación que ya existía
   (`HISTORIAL_USUARIO`).
3. A escribe el texto y presiona **Enviar**.
4. `VentanaChatUsuario` arma un `Mensaje` de tipo `MENSAJE_USUARIO` con `destinatario = B` y `texto`, y lo
   manda con `ConexionServidor.peticion(...)`, que le agrega un `idPeticion` y lo envía en otro hilo para no
   congelar la ventana.
5. En el servidor, el hilo de la `ConexionCliente` de A lee el objeto con `readObject()` y se lo pasa a
   `Enrutador.enrutar()`.
6. El `Enrutador` revisa que A tenga sesión, pone `remitente = A` y busca el manejador registrado para
   `MENSAJE_USUARIO`: `ManejadorChatUsuarios.mensaje()`.
7. `ManejadorChatUsuarios` valida el mensaje: tiene destinatario, no es para sí mismo, no está vacío, no
   pasa de 2000 caracteres y B sigue conectado (`Conexiones.estaConectado("B")`).
8. Crea una **copia** del mensaje con la fecha del servidor (sin el `idPeticion` de A) y la guarda en la
   conversación temporal `A|B` en memoria.
9. `Conexiones.enviarA("B", copia)` busca la `ConexionCliente` de B y la escribe en su socket
   (`writeObject`, `reset`, `flush`).
10. La `Bitacora` registra *"A → B: texto"* (consola, archivo, ventana del servidor y tabla `log_eventos`).
11. El servidor responde a A `OK {fecha}` con el mismo `idPeticion`; la ventana de A muestra el mensaje
    enviado con la hora del servidor.
12. En el cliente de B, el hilo que escucha al servidor recibe el `MENSAJE_USUARIO` y lo entrega en el hilo
    de Swing a `GestorChatsUsuarios`: si B tiene abierto el chat con A, el mensaje aparece ahí; si no, la
    ventana se abre sola y llega un aviso a **Notificaciones**.

## Flujos alternos
- **1a. B está desconectado:** si A selecciona a B en **Desconectados**, la ventana muestra *"Solo puedes
  mandar mensaje a usuarios conectados"* y no se abre el chat (para escribirle a un desconectado está el
  Chat de Amigos).
- **6a. A no ha iniciado sesión:** el `Enrutador` responde `ERROR` *"Primero inicia sesión"*.
- **7a. Mensaje vacío o muy largo:** el servidor responde `ERROR` (*"El mensaje está vacío"* o *"El
  mensaje es muy largo (máximo 2000 caracteres)"*) y la ventana de A lo muestra en rojo.
- **7b. B se desconectó justo antes de enviar:** el servidor responde `ERROR` *"B no está conectado"*; en
  la ventana de A aparece *No se envió "…": B no está conectado*. Además A ya había recibido el aviso
  `USUARIO_DESCONECTADO` y su ventana de chat indica que B se desconectó.
- **9a. Falla el envío al socket de B (se cayó su red):** `ConexionCliente.enviar()` regresa `false`,
  cierra esa conexión y el servidor responde a A que B no está conectado.
- **12a. Error inesperado en el servidor:** el `Enrutador` atrapa la excepción, la anota en el log y
  responde `ERROR` *"Error interno del servidor"*; el servidor sigue atendiendo a los demás.
- **Desconexión:** cuando A o B cierran sesión o se desconectan, `ManejadorChatUsuarios` borra todas sus
  conversaciones temporales y lo anota en el log. Las conversaciones del Chat de Amigos no se tocan.

## Postcondiciones
- B recibió el mensaje en tiempo real y A vio la confirmación con la hora del servidor.
- El mensaje queda en la conversación temporal `A|B` del servidor: si A o B cierran la ventana y la vuelven
  a abrir, siguen viendo la conversación mientras los dos estén conectados.
- El envío quedó registrado en el log del servidor.

## Reglas de negocio
| Regla | Dónde está |
|---|---|
| Todo mensaje pasa por el servidor, los clientes no se conectan entre sí | `Servidor`, `ConexionCliente`, `Conexiones.enviarA()` |
| Un hilo por cliente: el servidor atiende a muchos a la vez | `Servidor.iniciar()` |
| Sin sesión solo se aceptan LOGIN, REGISTRO y RECUPERAR_ACCESO | `Enrutador.PERMITIDOS_SIN_SESION` |
| El remitente lo pone el servidor, no el cliente | `Enrutador.enrutar()` |
| Solo se le escribe a usuarios conectados | `ManejadorChatUsuarios.mensaje()` |
| La conversación es temporal: vive en memoria y se borra al desconectarse | `ManejadorChatUsuarios.borrarConversacionesDe()` |
| Cada respuesta lleva el mismo `idPeticion` para que el cliente la empareje | `ConexionCliente.respuesta()` |

## Diagrama de caso de uso

```mermaid
flowchart LR
    A([Usuario A])
    B([Usuario B])
    S([Servidor de chat])
    subgraph Chat de Usuarios
        C1((Abrir chat con<br/>un conectado))
        C2((Enviar mensaje))
        C3((Validar y reenviar<br/>el mensaje))
        C4((Recibir mensaje))
        C5((Avisar que el<br/>destinatario no está))
        C6((Borrar conversación<br/>al desconectarse))
    end
    A --- C1
    A --- C2
    C2 -. include .-> C3
    C5 -. extend .-> C3
    C3 --- S
    C3 -. include .-> C4
    C4 --- B
    C6 --- S
```
