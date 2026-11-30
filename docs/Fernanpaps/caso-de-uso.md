# Caso de uso: Conectarse al servidor y recibir avisos en tiempo real

**Integrante 2 — Cliente y conexión compartida** · Fernanpaps

| Campo | Descripción |
|---|---|
| **Nombre** | Conectarse al servidor y recibir avisos en tiempo real |
| **Actor principal** | Usuario del cliente de chat |
| **Actor secundario** | Servidor de chat |
| **Clases involucradas** | `ClienteMain`, `Configuracion`, `ConexionServidor`, `VentanaLogin`, `SesionCliente`, `VentanaPrincipal`; en el servidor `Servidor`, `ConexionCliente`, `Enrutador`, `ManejadorAcceso` y `ManejadorPresencia` |

## Descripción
El usuario abre el programa y el cliente se conecta por un socket TCP al servidor indicado en
`cliente.properties`. Esa **única conexión** la comparten todas las ventanas del cliente: Login, Usuarios,
Amigos, Grupos, los chats y las notificaciones.

`ConexionServidor` tiene un hilo que **escucha al servidor todo el tiempo** (`escucha-servidor`) y otro que
**envía** las peticiones (`envios-servidor`). Así la interfaz nunca se congela esperando la red. Cada aviso
que llega (alguien se conectó, llegó un mensaje, una invitación) se entrega a las ventanas en el hilo de
Swing, que se actualizan solas sin cerrarlas ni recargarlas.

## Precondiciones
1. El servidor está corriendo y escuchando en el puerto configurado (5000 por defecto).
2. `cliente.properties` tiene la IP correcta del servidor (`servidor.host`) y el puerto (`servidor.puerto`).
3. El cliente y el servidor están en la misma red.

## Flujo principal
1. El usuario abre el programa (`ClienteMain`).
2. `Configuracion.cargar("cliente.properties")` lee la IP y el puerto del servidor.
3. `ConexionServidor.conectar(host, puerto)` abre el socket (espera máxima de 5 segundos), crea los flujos
   de objetos y arranca el hilo que escucha al servidor.
4. El servidor acepta la conexión (`Servidor.iniciar()`) y crea una `ConexionCliente` en su propio hilo
   para atender a este cliente.
5. El cliente muestra la ventana **Iniciar sesión** (`VentanaLogin`), que indica a qué servidor está conectado.
6. El usuario escribe su usuario y contraseña y presiona **Entrar**.
7. `VentanaLogin` manda la petición `LOGIN` con `ConexionServidor.peticion(...)`. Esta le pone un
   `idPeticion` para emparejar la respuesta y regresa de inmediato, sin congelar la ventana.
8. El servidor valida las credenciales (`ManejadorAcceso`), identifica la conexión con el usuario y
   responde `OK` con el mismo `idPeticion`.
9. El hilo de escucha recibe el `OK`, encuentra la petición pendiente y ejecuta la respuesta en el hilo de Swing.
10. `SesionCliente` abre las tres ventanas (**Usuarios, Amigos y Grupos**), crea los gestores de chats y
    notificaciones (cada uno se registra con `alRecibir(...)` para el tipo de mensaje que le toca) y pide
    los mensajes de amigos que llegaron mientras el usuario no estaba.
11. Mientras la sesión está abierta, cada aviso del servidor (por ejemplo `USUARIO_CONECTADO`) llega al hilo
    de escucha y se reparte a las ventanas interesadas, que se actualizan al momento.

## Flujos alternos
- **3a. El servidor no responde o la IP es incorrecta:** se muestra el mensaje *"No se pudo conectar al
  servidor …"*, con la sugerencia de revisar que el servidor esté corriendo y la IP de `cliente.properties`.
  El programa se cierra.
- **8a. Credenciales incorrectas o cuenta bloqueada:** el servidor responde `ERROR` (con
  `motivo = CUENTA_BLOQUEADA` si aplica) y `VentanaLogin` muestra el texto. La conexión sigue abierta para
  volver a intentar o recuperar el acceso.
- **11a. Se cae el servidor o la red:** el hilo de escucha detecta el cierre del socket. Todas las peticiones
  que esperaban respuesta reciben un `ERROR` *"Se perdió la conexión con el servidor"* y las ventanas avisan
  al usuario (`alDesconectarse`).
- **11b. El usuario cierra sesión:** se manda `LOGOUT`, se cierran las ventanas de la sesión y se regresa al
  login, sin cerrar la conexión.

## Postcondiciones
- El cliente queda conectado y con sesión iniciada; el servidor lo reporta como conectado a todos.
- Todas las ventanas reciben en tiempo real los cambios de estado, mensajes e invitaciones sin congelarse.

## Diagrama de caso de uso

```mermaid
flowchart LR
    U([Usuario])
    S([Servidor de chat])
    subgraph Cliente de chat
        C1((Conectarse al servidor))
        C2((Iniciar sesión))
        C3((Recibir avisos en tiempo real))
        C4((Detectar caída de conexión))
    end
    U --- C1
    U --- C2
    U --- C3
    C2 -. include .-> C1
    C3 -. include .-> C2
    C4 -. extend .-> C3
    C1 --- S
    C2 --- S
    C3 --- S
```
