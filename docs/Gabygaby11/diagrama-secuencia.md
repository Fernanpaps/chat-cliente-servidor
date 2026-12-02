# Diagrama de secuencia: tres intentos fallidos bloquean la cuenta

```mermaid
sequenceDiagram
    actor Usuario
    participant Ventana as VentanaLogin
    participant Conexion as ConexionServidor
    participant Servidor
    participant ConexionCliente
    participant Enrutador
    participant Manejador as ManejadorAcceso
    participant DAO as UsuarioDAO
    participant Bitacora
    participant MySQL

    Servidor->>ConexionCliente: Acepta el socket y asigna un hilo al cliente
    Note over Conexion,ConexionCliente: Intercambian objetos Mensaje mediante el socket TCP.

    loop Intentos fallidos 1 y 2
        Usuario->>Ventana: Escribe credenciales incorrectas y pulsa Entrar
        Ventana->>Conexion: peticion(LOGIN, usuario, contrasena)
        Conexion->>ConexionCliente: LOGIN
        ConexionCliente->>Enrutador: enrutar(conexion, mensaje)
        Enrutador->>Manejador: login(conexion, mensaje)
        Manejador->>DAO: buscar(usuario)
        DAO->>MySQL: SELECT cuenta en usuarios
        MySQL-->>DAO: cuenta y hash de contraseña
        DAO-->>Manejador: cuenta
        Manejador->>Manejador: Contrasenas.verificar() resulta falso
        Manejador->>DAO: registrarFallo(usuario)
        DAO->>MySQL: Incrementar intentos_fallidos y consultar total
        MySQL-->>DAO: total de intentos (1 o 2)
        DAO-->>Manejador: total menor que 3
        Manejador->>Bitacora: registrar intento fallido
        Manejador->>ConexionCliente: responder ERROR con intentos restantes
        ConexionCliente-->>Conexion: ERROR
        Conexion-->>Ventana: respuesta ERROR
        Ventana-->>Usuario: Muestra los intentos restantes
    end

    Usuario->>Ventana: Escribe otra contraseña incorrecta y pulsa Entrar
    Ventana->>Conexion: peticion(LOGIN, usuario, contrasena)
    Conexion->>ConexionCliente: LOGIN
    ConexionCliente->>Enrutador: enrutar(conexion, mensaje)
    Enrutador->>Manejador: login(conexion, mensaje)
    Manejador->>DAO: buscar(usuario)
    DAO->>MySQL: SELECT cuenta en usuarios
    MySQL-->>DAO: cuenta y hash de contraseña
    DAO-->>Manejador: cuenta
    Manejador->>Manejador: Contrasenas.verificar() resulta falso
    Manejador->>DAO: registrarFallo(usuario)
    DAO->>MySQL: Incrementar intentos_fallidos y consultar total
    MySQL-->>DAO: total de intentos = 3
    DAO-->>Manejador: 3
    Manejador->>DAO: bloquear(usuario)
    DAO->>MySQL: UPDATE usuarios SET bloqueado = TRUE, fecha_bloqueo = NOW()
    MySQL-->>DAO: bloqueo guardado
    DAO-->>Manejador: operación completada
    Manejador->>Bitacora: registrar cuenta bloqueada tras 3 intentos
    Note over Bitacora,MySQL: Bitacora muestra el evento y encola su persistencia en archivo y en log_eventos.
    Manejador->>ConexionCliente: enviar ERROR con motivo=CUENTA_BLOQUEADA
    ConexionCliente-->>Conexion: ERROR
    Conexion-->>Ventana: respuesta ERROR
    Ventana-->>Usuario: Informa del bloqueo y ofrece recuperar el acceso
```

## Explicación

`VentanaLogin` envía cada solicitud `LOGIN` mediante `ConexionServidor`. `ConexionCliente` lee el mensaje del socket y `Enrutador` lo entrega a `ManejadorAcceso.login()`. El manejador consulta la cuenta mediante `UsuarioDAO.buscar()` y verifica la contraseña con `Contrasenas`. Cuando no coincide, `UsuarioDAO.registrarFallo()` incrementa `intentos_fallidos` en MySQL y devuelve el total. En los dos primeros fallos, `ManejadorAcceso` responde `ERROR` con el número de intentos restantes. En el tercero, llama a `UsuarioDAO.bloquear()`, que guarda `bloqueado` y `fecha_bloqueo` en la tabla `usuarios`. Después registra el evento en `Bitacora` y envía `ERROR` con `motivo=CUENTA_BLOQUEADA`. `ConexionCliente` devuelve esa respuesta por el socket; `VentanaLogin` informa del bloqueo y ofrece abrir `VentanaRecuperar`. `CUENTA_BLOQUEADA` es el valor del campo `motivo`; el tipo de la respuesta sigue siendo `ERROR`.
