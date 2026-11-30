# Diagrama de secuencia: Conectarse, iniciar sesión y recibir un aviso en tiempo real

**Integrante 2 — Cliente y conexión compartida** · Fernanpaps

Acción: el usuario abre el cliente, se conecta al servidor, inicia sesión y después recibe el aviso de que
otro usuario se conectó, sin que la interfaz se congele.

```mermaid
sequenceDiagram
    actor U as Usuario
    participant CM as ClienteMain
    participant VL as VentanaLogin
    participant CS as ConexionServidor
    participant SV as Servidor / ConexionCliente
    participant EN as Enrutador
    participant MA as ManejadorAcceso
    participant DAO as UsuarioDAO
    participant BD as MySQL
    participant SC as SesionCliente / VentanaPrincipal

    U->>CM: Abre el programa
    CM->>CM: Configuracion.cargar("cliente.properties")
    CM->>CS: conectar(host, puerto)
    CS->>SV: Socket TCP + encabezado ObjectOutputStream
    SV->>SV: accept() y crea ConexionCliente (hilo nuevo)
    CS->>CS: Arranca hilo "escucha-servidor"
    CM->>VL: Muestra "Iniciar sesión"

    U->>VL: Usuario y contraseña, clic en Entrar
    VL->>CS: peticion(LOGIN {usuario, contrasena})
    Note over CS: Agrega idPeticion, guarda la respuesta pendiente<br/>y envía en el hilo "envios-servidor"
    CS->>SV: Mensaje LOGIN {idPeticion}
    SV->>EN: enrutar(conexion, LOGIN)
    EN->>MA: login()
    MA->>DAO: buscar(usuario)
    DAO->>BD: SELECT * FROM usuarios WHERE usuario = ?
    BD-->>DAO: fila del usuario
    MA->>MA: Contrasenas.verificar() correcto
    MA->>SV: identificar(usuario)
    MA->>DAO: registrarConexion(usuario)
    DAO->>BD: UPDATE usuarios SET intentos_fallidos = 0, ultima_conexion = NOW()
    MA-->>CS: OK {usuario, idPeticion}
    CS->>CS: Empareja idPeticion con la respuesta pendiente
    CS-->>VL: Respuesta OK (en el hilo de Swing)
    VL->>SC: alEntrar(usuario): abre Usuarios, Amigos y Grupos
    SC->>CS: alRecibir(USUARIO_CONECTADO, ...) y demás oyentes
    SC->>CS: peticion(LISTA_USUARIOS)
    CS->>SV: LISTA_USUARIOS
    SV-->>CS: OK {conectados, desconectados}
    CS-->>SC: Llena la lista de la Ventana 1

    Note over SV: Más tarde otro usuario inicia sesión
    SV-->>CS: USUARIO_CONECTADO {usuario}
    CS-->>SC: invokeLater: oyente de USUARIO_CONECTADO
    SC->>SC: Mueve al usuario a "Conectados"

    alt Credenciales incorrectas
        MA-->>CS: ERROR {texto, idPeticion}
        CS-->>VL: Muestra el error, la conexión sigue abierta
    else Se cae el servidor
        SV--xCS: Socket cerrado
        CS-->>VL: ERROR "Se perdió la conexión" a las peticiones pendientes
        CS-->>SC: alDesconectarse(): avisa al usuario
    end
```

## Explicación
1. **Conexión:** `ClienteMain` lee `cliente.properties` y llama a `ConexionServidor.conectar()`, que abre el
   socket y arranca el hilo que escucha al servidor. Del otro lado, el `Servidor` acepta la conexión y crea
   una `ConexionCliente` con su propio hilo; así atiende a muchos clientes a la vez.
2. **Petición con respuesta:** `peticion()` le pone un `idPeticion` al mensaje y guarda qué hacer con la
   respuesta. El envío se hace en otro hilo, así que la ventana nunca se congela.
3. **Todo pasa por el servidor:** el `Enrutador` manda el `LOGIN` a `ManejadorAcceso`, que consulta MySQL con
   `UsuarioDAO`, verifica el hash de la contraseña y asocia la conexión al usuario.
4. **Respuesta:** el servidor contesta `OK` con el mismo `idPeticion`. El hilo de escucha lo empareja y ejecuta
   la respuesta en el hilo de Swing, que es donde se pueden modificar las ventanas.
5. **Avisos en tiempo real:** después del login, las ventanas se registran con `alRecibir(tipo, ...)`. Cuando
   el servidor manda un aviso como `USUARIO_CONECTADO`, `ConexionServidor` lo reparte a las ventanas que lo
   escuchan y se actualizan solas.
6. **Fallas:** si el login falla, la conexión sigue abierta. Si se cae el servidor, las peticiones pendientes
   reciben un error y las ventanas avisan al usuario.
