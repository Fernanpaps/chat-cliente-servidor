# Ver la lista global y chatear con un usuario conectado

**Actor principal:** usuario con sesión iniciada. **Actor secundario:** destinatario conectado.

**Descripción.** Desde Usuarios se consulta quién está disponible y se abre una conversación temporal. El servidor entrega los mensajes y mantiene el historial mientras ambas sesiones sigan activas.

**Precondiciones.** El cliente tiene conexión con el servidor y una sesión válida. Para conversar, debe haber otra cuenta conectada.

## Flujo principal

1. Al abrir Usuarios, VentanaPrincipal solicita LISTA_USUARIOS. ManejadorPresencia consulta las cuentas con UsuarioDAO y las sesiones con Conexiones. La respuesta OK contiene las listas de conectados y desconectados y excluye al solicitante.
2. VentanaPrincipal actualiza ModeloUsuarios. Cuando otra persona entra o sale, el servidor avisa a los clientes y su nombre cambia de lista automáticamente.
3. El usuario selecciona un nombre conectado y pulsa **Enviar mensaje**. GestorChatsUsuarios abre VentanaChatUsuario y el cliente solicita HISTORIAL_USUARIO para mostrar los mensajes previos de esa sesión.
4. El usuario escribe y envía el texto. ManejadorChatUsuarios valida el mensaje y la disponibilidad del destinatario, entrega MENSAJE_USUARIO al otro cliente y confirma el envío con OK.
5. El destinatario puede responder desde su ventana de chat. Si cualquiera cierra solo esa ventana, puede abrirla de nuevo y consultar el historial temporal.

## Flujos alternos

- Si se registra una cuenta, el aviso USUARIO_CREADO permite mostrarla inicialmente entre los desconectados.
- Si el destinatario se desconecta antes del envío, el servidor devuelve ERROR. También rechaza mensajes vacíos o de más de 2000 caracteres.
- Si cualquiera cierra sesión o pierde la conexión, sus conversaciones temporales se eliminan. El historial del chat de Amigos se administra por separado.

**Postcondiciones.** Tras un envío correcto ambos participantes pueden consultar el mensaje mientras sus sesiones sigan activas. Al volver a iniciar sesión, una conversación global anterior comienza vacía.

```mermaid
flowchart TD
    U[Usuario] --> L([Consultar conectados y desconectados])
    U --> A([Abrir chat con un conectado])
    A --> H([Consultar historial temporal])
    A --> E([Enviar mensaje])
    E --> D[Destinatario conectado]
```
