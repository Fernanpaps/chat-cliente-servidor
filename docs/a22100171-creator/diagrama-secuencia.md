# Diagrama de secuencia: Mensaje a un amigo desconectado

## Acción documentada

Un usuario envía un mensaje a un amigo que está desconectado. El servidor valida la amistad, guarda el mensaje como pendiente y confirma el envío. Cuando el amigo inicia sesión, el cliente consulta sus mensajes no entregados y abre la conversación correspondiente.

```mermaid
sequenceDiagram
    actor Usuario
    participant Ventana as VentanaChatAmigo
    participant Conexion as ConexionServidor
    participant Servidor as Servidor / ConexionCliente / Enrutador
    participant Manejador as ManejadorChatAmigos
    participant DAO as AmistadDAO / MensajeAmigoDAO
    participant MySQL as MySQL
    Usuario->>Ventana: Escribe y envía un mensaje
    Ventana->>Conexion: peticion(MENSAJE_AMIGO {destinatario, texto})
    Conexion->>Servidor: MENSAJE_AMIGO
    Servidor->>Manejador: mensaje(conexion, mensaje)
    Manejador->>DAO: AmistadDAO.sonAmigos(remitente, destinatario)
    DAO->>MySQL: Consultar tabla amistades
    MySQL-->>DAO: true
    DAO-->>Manejador: true
    Note over Manejador: El destinatario está desconectado
    Manejador->>DAO: MensajeAmigoDAO.guardar(remitente, destinatario, texto, entregado = false)
    DAO->>MySQL: INSERT en mensajes_amigos
    MySQL-->>DAO: id y fecha
    DAO-->>Manejador: MensajeGuardado
    Manejador-->>Servidor: OK {fecha}
    Servidor-->>Conexion: OK
    Conexion-->>Ventana: OK {fecha}
    Ventana-->>Usuario: Muestra el mensaje enviado
    Note over Usuario,MySQL: Más tarde, el amigo inicia sesión
    Usuario->>Conexion: Inicia sesión
    Conexion->>Servidor: HISTORIAL_AMIGO {}
    Servidor->>Manejador: historial(conexion, mensaje)
    Manejador->>DAO: MensajeAmigoDAO.noEntregados(destinatario)
    DAO->>MySQL: SELECT mensajes con entregado = FALSE
    MySQL-->>DAO: Mensajes pendientes
    DAO-->>Manejador: Lista de mensajes
    Manejador-->>Servidor: OK con MENSAJE_AMIGO pendientes
    Servidor-->>Conexion: OK
    Conexion-->>Usuario: Respuesta de mensajes pendientes
    Note over Conexion,Ventana: GestorChatsAmigos abre VentanaChatAmigo
    Conexion->>Servidor: HISTORIAL_AMIGO {usuario del amigo}
    Servidor->>Manejador: historial(conversación)
    Manejador->>DAO: MensajeAmigoDAO.historial(...) y marcarEntregados(...)
    DAO->>MySQL: Consultar historial y actualizar entregado = TRUE
    MySQL-->>DAO: Historial actualizado
    DAO-->>Manejador: Mensajes de la conversación
    Manejador-->>Servidor: OK con historial
    Servidor-->>Conexion: OK
    Conexion-->>Ventana: Cargar historial
    Ventana-->>Usuario: Muestra la conversación guardada
```

## Explicación

`VentanaChatAmigo` crea la petición `MENSAJE_AMIGO` y `ConexionServidor` la transmite al servidor. `ManejadorChatAmigos` solo permite el envío cuando `AmistadDAO.sonAmigos()` confirma que los usuarios siguen siendo amigos. Como el destinatario está desconectado, el mensaje se guarda con `MensajeAmigoDAO.guardar(..., entregado = false)` y no se intenta entregarlo en ese momento; quien lo envió recibe `OK` con la fecha asignada.

Al entrar el destinatario, `GestorChatsAmigos` solicita `HISTORIAL_AMIGO` sin indicar un usuario. El manejador consulta `MensajeAmigoDAO.noEntregados()` y devuelve los mensajes pendientes en una respuesta `OK`. El gestor identifica al remitente y abre su `VentanaChatAmigo`. Esta ventana pide el historial de esa conversación con `HISTORIAL_AMIGO {usuario}`; el servidor devuelve el historial y marca como entregados los mensajes pendientes de ese remitente.
