# Presencia en la lista global

## Inicio de sesión y aviso a los demás usuarios

```mermaid
sequenceDiagram
    actor U as Usuario
    participant V as VentanaLogin
    participant C as ConexionServidor
    participant S as ConexionCliente / Enrutador
    participant A as ManejadorAcceso
    participant D as UsuarioDAO
    participant B as MySQL
    participant P as ManejadorPresencia
    participant O as VentanaPrincipal de los demás
    U->>V: Ingresar credenciales
    V->>C: Solicitar acceso
    C->>S: LOGIN
    S->>A: Procesar petición
    A->>D: buscar(usuario)
    D->>B: Consultar cuenta
    B-->>D: Resultado
    D-->>A: Datos de cuenta si existe
    alt Cuenta válida y sesión disponible
        A->>S: identificar(usuario)
        S->>P: Servidor.notificarConexion
        P-->>O: USUARIO_CONECTADO vía Conexiones y ConexionServidor
        O->>O: Mover usuario a Conectados
        A->>D: registrarConexion(usuario)
        D->>B: Actualizar cuenta
        A-->>C: OK vía ConexionCliente
        C-->>V: Acceso concedido
    else Acceso rechazado
        A-->>C: ERROR vía ConexionCliente
        C-->>V: Mostrar motivo
    end
```

El aviso llega a los demás clientes cuando el servidor identifica la conexión. La ventana de quien acaba de entrar obtiene su propia vista inicial mediante LISTA_USUARIOS.

## Cierre de sesión y limpieza del historial

```mermaid
sequenceDiagram
    actor U as Usuario
    participant V as VentanaPrincipal
    participant C as ConexionServidor
    participant S as ConexionCliente / Servidor
    participant P as ManejadorPresencia
    participant H as ManejadorChatUsuarios
    participant O as Otros clientes
    U->>V: Cerrar sesión
    V->>C: Solicitar salida
    C->>S: LOGOUT
    S->>S: Retirar sesión y notificar desconexión
    S->>P: Avisar salida
    P-->>O: USUARIO_DESCONECTADO
    O->>O: Mover nombre a Desconectados
    S->>H: Avisar salida
    H->>H: Borrar conversaciones temporales del usuario
    S-->>C: OK
```

La notificación actualiza las ventanas abiertas. El historial del chat de Usuarios reside en memoria, por lo que su limpieza no requiere borrar filas en MySQL. Cerrar únicamente la ventana de conversación mantiene activa la sesión.
