# Diagrama de clases

**Integrante 3 — Base de datos y registro del servidor** · ELI2116

El sistema tiene tres módulos de Maven: `comun` (clases que usan los dos lados), `servidor` y `cliente`. Como el
diagrama completo tiene más de 60 clases, se divide en partes que se conectan entre sí:

1. **`comun` y la red**: el protocolo de mensajes y las clases que mueven esos mensajes por el socket, en el
   servidor y en el cliente.
2. **Servidor**: 2.1 los módulos que atienden cada tipo de mensaje y 2.2 el acceso a la base de datos y la
   bitácora.
3. **Cliente**: la sesión, las ventanas y los gestores que las conectan con el servidor.

Al final se explica cómo se unen las tres partes.

### Notación
| Símbolo | Relación | Significado en este proyecto |
|---|---|---|
| `..\|>` (línea punteada con triángulo) | Implementación | La clase implementa una interfaz (`Serializable`, `Runnable`). |
| `*--` (rombo relleno) | Composición | El objeto crea y es dueño de la otra parte; no tiene sentido sin él. |
| `o--` (rombo vacío) | Agregación | El objeto guarda una colección de otros que tienen vida propia. |
| `-->` (flecha continua) | Asociación | La clase guarda una referencia a la otra en un atributo. |
| `..>` (flecha punteada) | Dependencia | La clase usa a la otra (la crea, la recibe como parámetro o llama a sus métodos estáticos) sin guardarla. |

Los miembros llevan `+` si son públicos, `-` si son privados y `~` si son de paquete. Un `$` al final indica que
el miembro es `static`. Las anotaciones `<<JFrame>>`, `<<JDialog>>` y `<<JPanel>>` indican la clase de Swing de la
que **hereda** cada ventana; se escribieron así en lugar de flechas de herencia para que el diagrama se pueda leer.
Solo se muestran los atributos y métodos importantes de cada clase, no todos los componentes de las ventanas.

## 1. Módulo `comun` y la red

```mermaid
classDiagram
    direction LR
    class Serializable {
        <<interface>>
    }
    class Runnable {
        <<interface>>
    }
    class Mensaje {
        -TipoMensaje tipo
        -String remitente
        -String destinatario
        -Map~String,String~ datos
        -LocalDateTime fecha
        -List~Mensaje~ mensajes
        +Mensaje(TipoMensaje tipo)
        +getTipo() TipoMensaje
        +get(String clave) String
        +put(String clave, String valor) Mensaje
        +putLista(String clave, Collection valores) Mensaje
        +getLista(String clave) List~String~
        +setRemitente(String remitente) Mensaje
        +setDestinatario(String destinatario) Mensaje
        +setFecha(LocalDateTime fecha) Mensaje
        +agregarMensaje(Mensaje mensaje) Mensaje
        +getMensajes() List~Mensaje~
    }
    class TipoMensaje {
        <<enumeration>>
        OK, ERROR
        LOGIN, REGISTRO, CUENTA_BLOQUEADA
        RECUPERAR_ACCESO, LOGOUT, ELIMINAR_CUENTA
        LISTA_USUARIOS, USUARIO_CONECTADO
        USUARIO_DESCONECTADO, USUARIO_CREADO
        USUARIO_ELIMINADO
        MENSAJE_USUARIO, HISTORIAL_USUARIO
        INVITACION_AMISTAD, RESPUESTA_AMISTAD
        ELIMINAR_AMIGO, LISTA_AMIGOS
        MENSAJE_AMIGO, HISTORIAL_AMIGO
        CREAR_GRUPO, INVITACION_GRUPO
        RESPUESTA_GRUPO, AGREGAR_MIEMBRO
        ELIMINAR_MIEMBRO, RENOMBRAR_GRUPO
        ELIMINAR_GRUPO, SALIR_GRUPO, LISTA_GRUPOS
        MENSAJE_GRUPO, HISTORIAL_GRUPO
    }
    class Configuracion {
        <<utility>>
        +cargar(String nombreArchivo)$ Properties
    }
    class ReglasCuenta {
        <<utility>>
        +int MAX_INTENTOS$
        +validarUsuario(String usuario)$ String
        +validarContrasena(String contrasena)$ String
        +validarPregunta(String pregunta, String respuesta)$ String
        +normalizarRespuesta(String respuesta)$ String
    }
    class Servidor {
        -int puerto
        -Conexiones conexiones
        -Enrutador enrutador
        -ServerSocket serverSocket
        +Servidor(int puerto)
        +iniciar()
        +detener()
        +alConectarse(Consumer oyente)
        +alDesconectarse(Consumer oyente)
        +getConexiones() Conexiones
        +getEnrutador() Enrutador
    }
    class ConexionCliente {
        -Socket socket
        -ObjectOutputStream salida
        -String usuario
        +run()
        +identificar(String usuario) boolean
        +cerrarSesion()
        +cerrar()
        +enviar(Mensaje mensaje) boolean
        +respuesta(Mensaje peticion, TipoMensaje tipo)$ Mensaje
        +responderOk(Mensaje peticion) boolean
        +responderError(Mensaje peticion, String texto) boolean
        +getUsuario() String
        +estaIdentificado() boolean
    }
    class Conexiones {
        -Map~String,ConexionCliente~ porUsuario
        +estaConectado(String usuario) boolean
        +usuariosConectados() Set~String~
        +obtener(String usuario) ConexionCliente
        +enviarA(String usuario, Mensaje mensaje) boolean
        +enviarATodos(Mensaje mensaje)
        +enviarATodosExcepto(String excepto, Mensaje mensaje)
    }
    class Enrutador {
        -Map~TipoMensaje,ManejadorMensaje~ manejadores
        +registrar(TipoMensaje tipo, ManejadorMensaje manejador)
        ~enrutar(ConexionCliente conexion, Mensaje mensaje)
    }
    class ManejadorMensaje {
        <<interface>>
        +manejar(ConexionCliente conexion, Mensaje mensaje)
    }
    class ConexionServidor {
        -Socket socket
        -ExecutorService envios
        -Map~String,Consumer~ pendientes
        -String usuario
        +conectar(String host, int puerto)$ ConexionServidor
        +get()$ ConexionServidor
        +enviar(Mensaje mensaje)
        +peticion(Mensaje mensaje, Consumer alResponder)
        +alRecibir(TipoMensaje tipo, Consumer oyente)
        +alDesconectarse(Runnable oyente)
        +cerrar()
    }

    Mensaje ..|> Serializable
    Mensaje --> TipoMensaje : tipo
    Mensaje o-- Mensaje : mensajes de un historial
    ConexionCliente ..|> Runnable
    Servidor *-- Conexiones
    Servidor *-- Enrutador
    Servidor ..> ConexionCliente : crea una por cliente
    ConexionCliente --> Servidor
    Enrutador --> Servidor
    Enrutador "1" o-- "*" ManejadorMensaje : uno por TipoMensaje
    Conexiones "1" o-- "*" ConexionCliente : usuario a conexión
    Enrutador ..> ConexionCliente
    ManejadorMensaje ..> Mensaje
    ConexionCliente ..> Mensaje : lee y escribe
    ConexionServidor ..> Mensaje : lee y escribe
    ConexionServidor .. ConexionCliente : socket TCP
```

**Cómo funciona esta parte.** `Mensaje` es lo único que viaja por la red: implementa `Serializable` para poder
mandarse con `ObjectOutputStream` / `ObjectInputStream`. Su `TipoMensaje` dice qué es (una petición, una respuesta
`OK`/`ERROR` o un aviso) y el mapa `datos` lleva los valores. Un mensaje puede contener otros mensajes, que es como
se manda un historial completo.

En el servidor, `Servidor` abre el `ServerSocket` y crea una `ConexionCliente` por cada cliente; cada una
implementa `Runnable` y corre en su propio hilo. `Servidor` es dueño de un `Enrutador` y de un objeto `Conexiones`
(composición). El `Enrutador` guarda un `ManejadorMensaje` por cada tipo de mensaje y le pasa cada mensaje que llega.
`Conexiones` relaciona a cada usuario con sesión iniciada con su `ConexionCliente`, y la usan los módulos para
saber quién está en línea y mandarle mensajes.

En el cliente, `ConexionServidor` es la única conexión del programa y la comparten todas las ventanas. Las dos
clases de conexión no se referencian en el código: se comunican por el **socket TCP**, por eso esa relación se
dibuja como una línea punteada sin flecha.

`Configuracion` lee `servidor.properties` o `cliente.properties`, y `ReglasCuenta` tiene las reglas de las cuentas
que revisan igual el cliente y el servidor. Las dos son clases de utilidad: solo tienen métodos `static`.

## 2. Servidor

### 2.1 Módulos que atienden los mensajes

```mermaid
classDiagram
    direction LR
    class ServidorMain {
        +main(String[] args)$
    }
    class VentanaServidor {
        <<JFrame>>
        -Servidor servidor
        +VentanaServidor(Servidor servidor)
    }
    class ManejadorAcceso {
        -UsuarioDAO usuarios
        -Map~String,FallosRecuperar~ fallosRecuperar
        +registrarEn(Servidor servidor)
        +alCrearCuenta(Consumer oyente)
        +alEliminarCuenta(Consumer oyente)
        +antesDeEliminarCuenta(Consumer accion)
        ~registro(ConexionCliente c, Mensaje m)
        ~login(ConexionCliente c, Mensaje m)
        ~recuperar(ConexionCliente c, Mensaje m)
        ~logout(ConexionCliente c, Mensaje m)
        ~eliminarCuenta(ConexionCliente c, Mensaje m)
    }
    class FallosRecuperar {
        ~int seguidos
        ~Instant pausadoHasta
    }
    class Contrasenas {
        <<utility>>
        +hash(String contrasena)$ String
        +verificar(String contrasena, String guardado)$ boolean
    }
    class ManejadorPresencia {
        -UsuarioDAO usuarios
        -Conexiones conexiones
        +registrarEn(Servidor servidor, ManejadorAcceso acceso)
        ~lista(ConexionCliente c, Mensaje m)
    }
    class ManejadorChatUsuarios {
        -Map~String,List~ conversaciones
        -Conexiones conexiones
        +registrarEn(Servidor servidor)
        ~mensaje(ConexionCliente c, Mensaje m)
        ~historial(ConexionCliente c, Mensaje m)
        -borrarConversacionesDe(String usuario)
    }
    class ManejadorAmistades {
        -UsuarioDAO usuarios
        -AmistadDAO amistades
        -MensajeAmigoDAO mensajesAmigos
        -Conexiones conexiones
        +registrarEn(Servidor servidor)
        ~invitar(ConexionCliente c, Mensaje m)
        ~responder(ConexionCliente c, Mensaje m)
        ~eliminar(ConexionCliente c, Mensaje m)
        ~lista(ConexionCliente c, Mensaje m)
    }
    class ManejadorChatAmigos {
        -AmistadDAO amistades
        -MensajeAmigoDAO mensajes
        -Conexiones conexiones
        +registrarEn(Servidor servidor)
        ~mensaje(ConexionCliente c, Mensaje m)
        ~historial(ConexionCliente c, Mensaje m)
        +enviarInvitacionGrupo(String de, String para, int idInvitacion, String nombreGrupo)
    }
    class ManejadorGrupos {
        +int MINIMO$
        -UsuarioDAO usuarios
        -GrupoDAO grupos
        -AmistadDAO amistades
        -ManejadorChatAmigos chatAmigos
        -Conexiones conexiones
        +registrarEn(Servidor servidor)
        ~crear(ConexionCliente c, Mensaje m)
        ~agregar(ConexionCliente c, Mensaje m)
        ~responder(ConexionCliente c, Mensaje m)
        ~eliminarMiembro(ConexionCliente c, Mensaje m)
        ~renombrar(ConexionCliente c, Mensaje m)
        ~eliminarGrupo(ConexionCliente c, Mensaje m)
        ~salir(ConexionCliente c, Mensaje m)
        ~lista(ConexionCliente c, Mensaje m)
        +cuentaEliminada(String usuario)
    }
    class ManejadorChatGrupos {
        -GrupoDAO grupos
        -MensajeGrupoDAO mensajes
        -Conexiones conexiones
        +registrarEn(Servidor servidor)
        ~mensaje(ConexionCliente c, Mensaje m)
        ~historial(ConexionCliente c, Mensaje m)
    }
    class Servidor
    class Conexiones
    class BaseDatos
    class UsuarioDAO
    class AmistadDAO
    class MensajeAmigoDAO
    class GrupoDAO
    class MensajeGrupoDAO

    ServidorMain ..> Servidor : crea
    ServidorMain ..> BaseDatos : crea
    ServidorMain ..> VentanaServidor : crea
    ServidorMain ..> ManejadorAcceso : crea y registra
    ServidorMain ..> ManejadorGrupos : crea y registra
    VentanaServidor --> Servidor
    ManejadorAcceso --> UsuarioDAO
    ManejadorAcceso *-- FallosRecuperar
    ManejadorAcceso ..> Contrasenas
    ManejadorAcceso ..> ManejadorGrupos : cuentaEliminada() antes de borrar
    ManejadorPresencia --> UsuarioDAO
    ManejadorPresencia --> Conexiones
    ManejadorPresencia ..> ManejadorAcceso : alCrearCuenta / alEliminarCuenta
    ManejadorChatUsuarios --> Conexiones
    ManejadorAmistades --> UsuarioDAO
    ManejadorAmistades --> AmistadDAO
    ManejadorAmistades --> MensajeAmigoDAO
    ManejadorAmistades --> Conexiones
    ManejadorChatAmigos --> AmistadDAO
    ManejadorChatAmigos --> MensajeAmigoDAO
    ManejadorChatAmigos --> Conexiones
    ManejadorGrupos --> UsuarioDAO
    ManejadorGrupos --> GrupoDAO
    ManejadorGrupos --> AmistadDAO
    ManejadorGrupos --> ManejadorChatAmigos : invitaciones por el chat
    ManejadorGrupos --> Conexiones
    ManejadorChatGrupos --> GrupoDAO
    ManejadorChatGrupos --> MensajeGrupoDAO
    ManejadorChatGrupos --> Conexiones
```

**Cómo funciona esta parte.** `ServidorMain` arma todo el servidor al arrancar: lee `servidor.properties`, crea
`BaseDatos` y los DAO, inicia la `Bitacora`, crea el `Servidor`, la `VentanaServidor` y un manejador por cada parte
del proyecto. A todos los manejadores les llama `registrarEn(servidor)` (en el diagrama solo se dibujan dos flechas
de "crea y registra" para no llenarlo de líneas, pero `ServidorMain` crea los siete).

Ningún manejador **implementa** la interfaz `ManejadorMensaje` como clase. En `registrarEn()` cada uno registra sus
métodos en el `Enrutador` con referencias a método, por ejemplo
`servidor.getEnrutador().registrar(TipoMensaje.REGISTRO, this::registro)`; Java convierte cada `this::metodo` en un
objeto que implementa `ManejadorMensaje`. Por eso todos los métodos que atienden mensajes reciben
`(ConexionCliente, Mensaje)`. Además, los manejadores que mandan avisos a otros usuarios (todos menos
`ManejadorAcceso`) guardan en `registrarEn()` la referencia a `Conexiones` del servidor.

Relaciones entre módulos:
- `ManejadorPresencia` se suscribe a `ManejadorAcceso` (`alCrearCuenta`, `alEliminarCuenta`) para avisar a todos
  cuando se crea o se borra una cuenta, y al `Servidor` (`alConectarse`, `alDesconectarse`) para avisar quién se
  conecta.
- `ManejadorChatUsuarios` se suscribe a `alDesconectarse` del `Servidor` para borrar las conversaciones temporales
  de quien se va. Esas conversaciones viven en su mapa `conversaciones`, no en la base de datos.
- `ManejadorGrupos` usa a `ManejadorChatAmigos` porque las invitaciones a un grupo llegan como mensaje en el chat de
  amigos.
- `ManejadorAcceso` llama a `ManejadorGrupos.cuentaEliminada()` antes de borrar una cuenta; esta conexión la hace
  `ServidorMain` con `acceso.antesDeEliminarCuenta(manejadorGrupos::cuentaEliminada)`.
- `FallosRecuperar` es una clase interna privada de `ManejadorAcceso` que cuenta las respuestas de seguridad
  incorrectas seguidas.
- Todos los manejadores escriben en la bitácora con los métodos estáticos de `Bitacora` (dependencia que no se dibuja
  en cada clase para no saturar el diagrama).

### 2.2 Base de datos y bitácora

```mermaid
classDiagram
    direction TB
    class BaseDatos {
        -String url
        -String usuario
        -String contrasena
        +BaseDatos(Properties config)
        +conectar() Connection
        +verificar()
        +actualizarEsquema()
        +getDescripcion() String
    }
    class Bitacora {
        <<utility>>
        -BufferedWriter archivo$
        -BaseDatos bd$
        -List~Consumer~ OYENTES$
        +iniciar(Path carpeta, BaseDatos baseDatos)$
        +registrar(String categoria, String usuario, String descripcion)$
        +registrar(String categoria, String descripcion)$
        +error(String categoria, String descripcion, Throwable causa)$
        +agregarOyente(Consumer oyente)$
        +historial(int limite)$ List~String~
        +detener()$
    }
    class UsuarioDAO {
        -BaseDatos bd
        +crear(String usuario, String contrasenaHash, String pregunta, String respuestaHash) boolean
        +buscar(String usuario) Optional~Usuario~
        +existe(String usuario) boolean
        +todos() List~String~
        +registrarFallo(String usuario) int
        +bloquear(String usuario)
        +desbloquear(String usuario)
        +registrarConexion(String usuario)
        +cambiarContrasena(String usuario, String contrasenaHash)
        +eliminar(String usuario) boolean
    }
    class AmistadDAO {
        -BaseDatos bd
        +crearInvitacion(String remitente, String destinatario) Invitacion
        +buscarInvitacion(int id) Optional~Invitacion~
        +invitacionPendiente(String a, String b) Optional~Invitacion~
        +recibidas(String usuario) List~Invitacion~
        +enviadas(String usuario) List~Invitacion~
        +responder(int id, boolean aceptar) boolean
        +sonAmigos(String a, String b) boolean
        +amigosDe(String usuario) List~String~
        +eliminarAmistad(String a, String b) boolean
    }
    class MensajeAmigoDAO {
        -BaseDatos bd
        +guardar(String remitente, String destinatario, String texto, boolean entregado) MensajeGuardado
        +historial(String a, String b, int limite) List~MensajeGuardado~
        +noEntregados(String destinatario) List~MensajeGuardado~
        +marcarEntregados(String remitente, String destinatario) int
        +marcarPendiente(long id)
        +borrarConversacion(String a, String b) int
    }
    class GrupoDAO {
        -BaseDatos bd
        +crear(String nombre, String dueno, List invitados) int
        +buscar(int id) Optional~Grupo~
        +gruposDe(String usuario) List~Grupo~
        +renombrar(int grupoId, String nombre)
        +cambiarDueno(int grupoId, String nuevoDueno)
        +eliminar(int grupoId)
        +miembros(int grupoId) List~String~
        +quitarMiembro(int grupoId, String usuario) boolean
        +invitar(int grupoId, String invitado, String invitadoPor) int
        +pendientes(int grupoId) List~String~
        +invitacionesDe(String usuario) List~InvitacionGrupo~
        +responderInvitacion(int id, boolean aceptar) boolean
        +conteo(int grupoId) int
    }
    class MensajeGrupoDAO {
        -BaseDatos bd
        +guardar(int grupoId, String remitente, String texto) MensajeGuardado
        +historial(int grupoId, int limite) List~MensajeGuardado~
    }
    class Usuario {
        <<record>>
        String usuario
        String contrasenaHash
        String preguntaSeguridad
        String respuestaHash
        int intentosFallidos
        boolean bloqueado
        LocalDateTime fechaBloqueo
        LocalDateTime creadoEn
        LocalDateTime ultimaConexion
    }
    class Invitacion {
        <<record>>
        int id
        String remitente
        String destinatario
        String estado
        LocalDateTime fecha
        +pendiente() boolean
    }
    class Grupo {
        <<record>>
        int id
        String nombre
        String dueno
        LocalDateTime creadoEn
    }
    class InvitacionGrupo {
        <<record>>
        int id
        int grupoId
        String nombreGrupo
        String invitado
        String invitadoPor
        String estado
        LocalDateTime fecha
        +pendiente() boolean
    }
    class MensajeGuardado {
        <<record>>
        long id
        String remitente
        String destino
        String texto
        LocalDateTime fecha
        Integer invitacionGrupo
        String estadoInvitacion
    }

    UsuarioDAO --> BaseDatos
    AmistadDAO --> BaseDatos
    MensajeAmigoDAO --> BaseDatos
    GrupoDAO --> BaseDatos
    MensajeGrupoDAO --> BaseDatos
    Bitacora --> BaseDatos
    UsuarioDAO ..> Usuario : crea
    AmistadDAO ..> Invitacion : crea
    GrupoDAO ..> Grupo : crea
    GrupoDAO ..> InvitacionGrupo : crea
    MensajeAmigoDAO ..> MensajeGuardado : crea
    MensajeGrupoDAO ..> MensajeGuardado : crea

    note for UsuarioDAO "tabla usuarios"
    note for AmistadDAO "tablas invitaciones_amistad y amistades"
    note for MensajeAmigoDAO "tabla mensajes_amigos"
    note for GrupoDAO "tablas grupos, miembros_grupo e invitaciones_grupo"
    note for MensajeGrupoDAO "tabla mensajes_grupo"
    note for Bitacora "tabla log_eventos y archivo logs/servidor-AAAA-MM-DD.log"
```

**Cómo funciona esta parte.** Se usa el patrón **DAO** (*Data Access Object*): cada tema tiene una clase que es la
única que escribe SQL sobre sus tablas, y los manejadores solo llaman a sus métodos. Todos los DAO y la `Bitacora`
guardan el mismo objeto `BaseDatos` (asociación), que se crea una sola vez en `ServidorMain`. Cada método abre y
cierra su propia conexión con `BaseDatos.conectar()` dentro de un `try-with-resources` y usa `PreparedStatement`
con `?`.

Las clases marcadas `<<record>>` son *records* de Java: objetos de solo lectura que representan una fila leída de
la base. Los DAO los crean al leer un `ResultSet` (dependencia). `MensajeGuardado` sirve para los dos chats que se
guardan: el de amigos y el de grupos.

`Bitacora` es una clase de utilidad con todo `static` para que cualquier módulo pueda llamar
`Bitacora.registrar(...)` sin recibirla como parámetro. Cada evento se imprime en la consola, se avisa a sus oyentes
(la `VentanaServidor` se registra con `agregarOyente()` para mostrar el log en vivo) y un hilo aparte lo escribe en
el archivo del día y en la tabla `log_eventos`.

## 3. Cliente

```mermaid
classDiagram
    direction LR
    class ClienteMain {
        +main(String[] args)$
        +mostrarLogin(ConexionServidor conexion)$
    }
    class ConexionServidor
    class VentanaLogin {
        <<JFrame>>
        -ConexionServidor conexion
        +setUsuario(String usuario)
        -entrar()
        -abrirRecuperar()
    }
    class VentanaRegistro {
        <<JDialog>>
        -ConexionServidor conexion
        -Consumer alCrear
        -crear()
    }
    class VentanaRecuperar {
        <<JDialog>>
        -ConexionServidor conexion
        -buscarPregunta()
        -cambiar()
    }
    class Formulario {
        <<JPanel>>
        ~agregar(String etiqueta, JComponent campo)
        ~mostrar(JLabel estado, String texto, boolean error)$
    }
    class SesionCliente {
        -ConexionServidor conexion
        -VentanaPrincipal principal
        -VentanaNotificaciones notificaciones
        -GestorChatsUsuarios chatsUsuarios
        -GestorAmistades amistades
        -GestorChatsAmigos chatsAmigos
        -GestorGrupos grupos
        -GestorChatsGrupos chatsGrupos
        +mostrar()
        +notificar(String texto)
        +abrirAmigos() VentanaAmigos
        +abrirGrupos() VentanaGrupos
    }
    class VentanaPrincipal {
        <<JFrame>>
        -ConexionServidor conexion
        -ModeloUsuarios conectados
        -ModeloUsuarios desconectados
        +setAlAbrirChat(Consumer accion)
        +setAlAgregarAmigo(Consumer accion)
        +verConectados() List~String~
        +verDesconectados() List~String~
    }
    class ModeloUsuarios {
        <<DefaultListModel>>
        +agregar(String usuario)
        +quitar(String usuario)
        +poner(Iterable usuarios)
    }
    class VentanaNotificaciones {
        <<JFrame>>
        +notificar(String texto)
        +getSinLeer() int
    }
    class GestorChatsUsuarios {
        -ConexionServidor conexion
        -Map~String,VentanaChatUsuario~ abiertas
        +abrir(String usuario) VentanaChatUsuario
        +cerrarTodo()
    }
    class VentanaChatUsuario {
        <<JFrame>>
        -ConexionServidor conexion
        -String otro
        -PanelConversacion panel
    }
    class GestorAmistades {
        -ConexionServidor conexion
        +actualizar()
        +invitar(String usuario, Consumer resultado)
        +responder(Mensaje invitacion, boolean aceptar, Consumer resultado)
        +eliminar(String amigo, Consumer resultado)
        +getAmigos() List~String~
        +esAmigo(String usuario) boolean
    }
    class VentanaAmigos {
        <<JFrame>>
        -GestorAmistades gestor
        -ModeloUsuarios conectados
        -ModeloUsuarios desconectados
    }
    class GestorChatsAmigos {
        -ConexionServidor conexion
        -GestorAmistades amistades
        -GestorGrupos grupos
        -Map~String,VentanaChatAmigo~ abiertas
        +abrir(String amigo) VentanaChatAmigo
        +revisarPendientes()
        +cerrarTodo()
    }
    class VentanaChatAmigo {
        <<JFrame>>
        -ConexionServidor conexion
        -String amigo
        -PanelConversacion panel
        -GestorGrupos grupos
    }
    class GestorGrupos {
        -ConexionServidor conexion
        +actualizar()
        +crear(String nombre, Collection invitados, Consumer resultado)
        +invitar(String grupo, String usuario, Consumer resultado)
        +responder(Mensaje invitacion, boolean aceptar, Consumer resultado)
        +renombrar(String grupo, String nombre, Consumer resultado)
        +eliminar(String grupo, Consumer resultado)
        +salir(String grupo, Consumer resultado)
    }
    class VentanaGrupos {
        <<JFrame>>
        -GestorGrupos gestor
    }
    class DialogoCrearGrupo {
        <<JDialog>>
        -GestorGrupos gestor
        -ModeloUsuarios usuarios
    }
    class GestorChatsGrupos {
        -ConexionServidor conexion
        -GestorGrupos grupos
        -Map~String,VentanaChatGrupo~ abiertas
        +abrir(String grupo, String nombre) VentanaChatGrupo
        +cerrarTodo()
    }
    class VentanaChatGrupo {
        <<JFrame>>
        -ConexionServidor conexion
        -String grupo
        -PanelConversacion panel
    }
    class PanelConversacion {
        <<JPanel>>
        +agregar(String remitente, String texto, LocalDateTime fecha)
        +ponerMensajes(List mensajes)
        +agregarAviso(String texto)
        +setAlEnviar(Consumer accion)
    }

    ClienteMain ..> ConexionServidor : conectar()
    ClienteMain ..> VentanaLogin : crea
    ClienteMain ..> SesionCliente : crea al entrar
    VentanaLogin --> ConexionServidor
    VentanaLogin ..> VentanaRegistro : crea
    VentanaLogin ..> VentanaRecuperar : crea
    VentanaLogin ..> Formulario
    VentanaRegistro --> ConexionServidor
    VentanaRegistro ..> Formulario
    VentanaRecuperar --> ConexionServidor
    VentanaRecuperar ..> Formulario
    SesionCliente --> ConexionServidor
    SesionCliente *-- VentanaPrincipal
    SesionCliente *-- VentanaNotificaciones
    SesionCliente *-- GestorChatsUsuarios
    SesionCliente *-- GestorAmistades
    SesionCliente *-- GestorChatsAmigos
    SesionCliente *-- GestorGrupos
    SesionCliente *-- GestorChatsGrupos
    SesionCliente *-- VentanaAmigos
    SesionCliente *-- VentanaGrupos
    VentanaPrincipal --> ConexionServidor
    VentanaPrincipal "1" *-- "2" ModeloUsuarios
    GestorChatsUsuarios --> ConexionServidor
    GestorChatsUsuarios "1" *-- "*" VentanaChatUsuario
    VentanaChatUsuario --> ConexionServidor
    VentanaChatUsuario *-- PanelConversacion
    GestorAmistades --> ConexionServidor
    VentanaAmigos --> GestorAmistades
    VentanaAmigos *-- ModeloUsuarios
    GestorChatsAmigos --> ConexionServidor
    GestorChatsAmigos --> GestorAmistades
    GestorChatsAmigos --> GestorGrupos
    GestorChatsAmigos "1" *-- "*" VentanaChatAmigo
    VentanaChatAmigo --> ConexionServidor
    VentanaChatAmigo --> GestorGrupos
    VentanaChatAmigo *-- PanelConversacion
    GestorGrupos --> ConexionServidor
    VentanaGrupos --> GestorGrupos
    VentanaGrupos ..> DialogoCrearGrupo : crea
    DialogoCrearGrupo --> GestorGrupos
    DialogoCrearGrupo *-- ModeloUsuarios
    GestorChatsGrupos --> ConexionServidor
    GestorChatsGrupos --> GestorGrupos
    GestorChatsGrupos "1" *-- "*" VentanaChatGrupo
    VentanaChatGrupo --> ConexionServidor
    VentanaChatGrupo *-- PanelConversacion
```

**Cómo funciona esta parte.** `ClienteMain` lee `cliente.properties`, se conecta con
`ConexionServidor.conectar()` y abre `VentanaLogin`. Desde ahí se crean `VentanaRegistro` y `VentanaRecuperar`;
las tres arman sus campos con `Formulario`. Cuando el inicio de sesión sale bien, `ClienteMain` crea una
`SesionCliente`, que es la dueña (composición) de todo lo que existe mientras la sesión está abierta: la ventana
Usuarios (`VentanaPrincipal`), la de notificaciones, las ventanas Amigos y Grupos, y un **gestor** por cada parte.
Al cerrar sesión, la `SesionCliente` cierra todo y se vuelve a mostrar el login.

Los **gestores** separan la lógica de las ventanas: `GestorAmistades` y `GestorGrupos` guardan el estado (amigos,
invitaciones, grupos) y hacen las peticiones al servidor; `GestorChatsUsuarios`, `GestorChatsAmigos` y
`GestorChatsGrupos` crean y recuerdan las ventanas de chat abiertas (un mapa por nombre, por eso la composición
"1 a muchos") y les entregan los mensajes que llegan. Las tres ventanas de chat reutilizan el mismo
`PanelConversacion` para mostrar la conversación. `ModeloUsuarios` es la lista ordenada que usan la ventana
Usuarios, la ventana Amigos y el diálogo para crear un grupo.

Casi todas las clases guardan la misma `ConexionServidor`: con `peticion()` mandan algo y reciben la respuesta, y
con `alRecibir()` se suscriben a los avisos del servidor (por ejemplo, `VentanaPrincipal` escucha
`USUARIO_CONECTADO`, `USUARIO_DESCONECTADO`, `USUARIO_CREADO` y `USUARIO_ELIMINADO`). Las respuestas y los avisos
siempre se ejecutan en el hilo de Swing, así que las ventanas se actualizan solas sin congelarse.

## Cómo se conectan las tres partes
1. **`comun` es la dependencia compartida.** Los módulos `servidor` y `cliente` dependen de `comun` en su `pom.xml`;
   entre ellos no hay ninguna dependencia de código. `Mensaje` y `TipoMensaje` son el "idioma" que hablan los dos
   lados, y `ReglasCuenta` y `Configuracion` se usan en ambos.
2. **La única unión entre cliente y servidor es el socket.** Una ventana del cliente llama a
   `ConexionServidor.peticion(mensaje)`; el objeto `Mensaje` viaja por TCP, lo lee la `ConexionCliente` del
   servidor, el `Enrutador` lo entrega al manejador del módulo (diagrama 2.1), el manejador usa sus DAO para leer o
   guardar en MySQL (diagrama 2.2) y responde con `OK` o `ERROR`. Los avisos para otros usuarios salen por
   `Conexiones` y los recibe la `ConexionServidor` de cada cliente, que los pasa al gestor o a la ventana suscrita
   (diagrama 3).
3. **Cada parte del proyecto tiene su par cliente-servidor.** Los paquetes se llaman igual en los dos módulos:
   `acceso`, `usuarios`/`presencia`, `chatusuarios`, `amistades`, `chatamigos`, `grupos` y `chatgrupos`. Por ejemplo,
   `VentanaRegistro` (cliente) manda `REGISTRO` y lo atiende `ManejadorAcceso` (servidor), que usa `UsuarioDAO`.
