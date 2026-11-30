# Chat Cliente-Servidor

Práctica colaborativa: sistema de chat en Java con modelo **cliente-servidor**.
**Todo pasa por el servidor**: un mensaje entre dos usuarios llega primero al
servidor y el servidor lo reenvía. Solo el servidor se conecta a la base de datos.

- **Servidor**: la laptop del equipo que corre `servidor` + MySQL.
- **Clientes**: cada compañero corre `cliente` y se conecta por la red local.

## Tecnologías
| Qué | Versión |
|---|---|
| Java (JDK) | **24** (el que usa el equipo; el código compila a nivel 17) |
| IDE | Apache NetBeans (todos la misma versión) |
| Proyecto | Maven (viene incluido en NetBeans) |
| Interfaz | Swing (JFrame Form de NetBeans) |
| Comunicación | Sockets TCP (`ServerSocket` / `Socket`) |
| Base de datos | MySQL 8 |

## Estructura
```
chat-cliente-servidor/
├── pom.xml              proyecto padre (abre este en NetBeans)
├── comun/               clases compartidas: Mensaje, TipoMensaje, Configuracion
├── servidor/            corre en la laptop del servidor (único que usa MySQL)
│   └── chat.servidor.*  red, bd, log, acceso, presencia, chatusuarios,
│                        amistades, chatamigos, grupos, chatgrupos
├── cliente/             lo que corre cada compañero (ventanas)
│   └── chat.cliente.*   red, acceso, usuarios, chatusuarios,
│                        amistades, chatamigos, grupos, chatgrupos
├── bd/esquema.sql       script de la base de datos
└── docs/                documentación (técnica y manual de usuario)
```
Cada paquete tiene un `package-info.java` que dice qué integrante es responsable.

## Reparto
| # | Parte | Paquetes | Debe demostrar |
|---|---|---|---|
| 1 | Servidor y comunicación | `servidor.red`, `comun` | Dos clientes se conectan y un mensaje de A llega a B pasando por el servidor |
| 2 | Cliente y conexión compartida | `cliente.red`, `comun` | El cliente recibe mensajes y cambios de estado sin congelar la interfaz |
| 3 | Base de datos y log | `servidor.bd`, `servidor.log`, `bd/` | Al reiniciar el servidor siguen usuarios, invitaciones e historiales; el log permite seguir lo ocurrido |
| 4 | Acceso y cuentas | `*.acceso` | 3 fallos bloquean la cuenta, queda en la BD y se puede recuperar el acceso |
| 5 | Lista global y presencia | `servidor.presencia`, `cliente.usuarios` | Una cuenta nueva aparece en todas las listas y cambia de sección al conectarse/desconectarse |
| 6 | Chat de Usuarios | `*.chatusuarios` | Cerrar y reabrir conserva mensajes; desconectarse borra la conversación sin afectar Amigos |
| 7 | Amistades e invitaciones | `*.amistades` | Un desconectado recibe su invitación al volver, incluso tras reiniciar el servidor |
| 8 | Chat de Amigos | `*.chatamigos` | B se reconecta y lee lo que A le envió; historial separado del de Usuarios |
| 9 | Administración de grupos | `*.grupos` | Una invitación pendiente cuenta para el mínimo de 3; si quedan 2 se borra el grupo |
| 10 | Chat de Grupos | `*.chatgrupos` | Tres clientes ven la misma conversación; quien entra después lee los mensajes anteriores |

## Cómo empezar (cada integrante)
1. Instala **JDK 24**, **NetBeans 25** y **Git**. El integrante 3 y el servidor también **MySQL**.
2. Acepta la invitación al repositorio que te llega por correo o en GitHub.
3. En NetBeans: **Team → Git → Clone**, pega
   `https://github.com/Fernanpaps/chat-cliente-servidor.git`
   y abre el proyecto `chat-cliente-servidor` (el padre). Te muestra los módulos
   `comun`, `servidor` y `cliente`.
4. Haz **Clean and Build** en el proyecto padre.
5. Lee [CONTRIBUTING.md](CONTRIBUTING.md) antes de subir cualquier cambio.

## Cómo correrlo
1. Crea la base de datos ejecutando `bd/esquema.sql` en MySQL.
2. Si tu MySQL tiene contraseña, copia `servidor/src/main/resources/servidor.properties`
   a la carpeta `servidor/` (queda `servidor/servidor.properties`) y pon tu contraseña
   ahí. Esa copia está en `.gitignore` y no se sube.
3. Corre el módulo **servidor** (clic derecho → Run). Se abre la **ventana del servidor**
   con el historial en vivo de todo lo que pasa, los conectados y la IP a la que se
   conectan los clientes. (Con el argumento `--sin-ventana` corre solo en consola.)
4. Corre el módulo **cliente** las veces que quieras (cada uno es un usuario). Al entrar
   se abren las tres ventanas: Usuarios, Amigos y Grupos.
   Para conectarte a otra laptop copia `cliente/src/main/resources/cliente.properties`
   a la carpeta `cliente/` y pon la IP del servidor en `servidor.host`.

Con los `.jar` el archivo `.properties` va en la misma carpeta desde donde se ejecuta el `.jar`.

### Paquete para instalar sin NetBeans
En PowerShell, desde la carpeta del proyecto:
```
powershell -ExecutionPolicy Bypass -File scripts\armar-entrega.ps1
```
Compila y crea `entrega\Chat-Cliente.zip` (lo que se reparte a los compañeros: el `.jar`,
`cliente.properties` con la IP del servidor, `Iniciar chat.bat` y un `LEEME.txt`) y
`entrega\Chat-Servidor\` (solo para la laptop del servidor; lleva la contraseña de MySQL).
Si la IP cambia: `... armar-entrega.ps1 -IpServidor 10.0.0.25`.

El día de la entrega se generan `chat-servidor.jar` y `chat-cliente.jar`
(en `servidor/target` y `cliente/target` después de Clean and Build) para
instalarlos sin NetBeans.

## Instrucciones del profesor
Están en [docs/INSTRUCCIONES.md](docs/INSTRUCCIONES.md), con una tabla de cómo las cumple el sistema.

## Red del salón
- La laptop del servidor debe permitir el puerto **5000** en el Firewall de Windows.
- Para saber la IP del servidor: `ipconfig` → "Dirección IPv4".
- Prueben antes de la entrega que las computadoras se ven entre sí en la red de la escuela.
