# Diagrama de la base de datos

**Integrante 3 — Base de datos y registro del servidor** · ELI2116

La base de datos se llama `chat` y la crea el script `bd/esquema.sql` en **MySQL 8**. Solo el **servidor** se
conecta a ella (clase `BaseDatos`); los clientes nunca tocan MySQL, todo lo piden al servidor por el socket.

Características generales del esquema:
- Juego de caracteres `utf8mb4` con intercalación `utf8mb4_unicode_ci`: acepta acentos y emojis, y compara el
  texto sin distinguir mayúsculas.
- Todas las tablas usan el motor **InnoDB**, que es el que permite llaves foráneas y transacciones.
- El script se puede ejecutar varias veces: usa `CREATE ... IF NOT EXISTS`, así que solo crea lo que falta y no
  borra datos. Si una base se creó con una versión anterior del script, `BaseDatos.actualizarEsquema()` la pone al
  día al arrancar el servidor.
- Los usuarios se identifican por su **nombre de usuario**, que nunca cambia. Por eso las demás tablas guardan
  directamente el nombre (`VARCHAR(30)`) en lugar de un id numérico.

## Diagrama entidad-relación

```mermaid
erDiagram
    usuarios {
        VARCHAR(30) usuario PK
        VARCHAR(255) contrasena_hash "hash PBKDF2, nunca el texto"
        VARCHAR(200) pregunta_seguridad "NULL"
        VARCHAR(255) respuesta_hash "NULL, hash PBKDF2"
        INT intentos_fallidos "DEFAULT 0"
        BOOLEAN bloqueado "DEFAULT FALSE"
        DATETIME fecha_bloqueo "NULL"
        DATETIME creado_en "DEFAULT CURRENT_TIMESTAMP"
        DATETIME ultima_conexion "NULL"
    }
    invitaciones_amistad {
        INT id PK "AUTO_INCREMENT"
        VARCHAR(30) remitente FK
        VARCHAR(30) destinatario FK
        ENUM estado "PENDIENTE, ACEPTADA o RECHAZADA"
        DATETIME fecha "DEFAULT CURRENT_TIMESTAMP"
        DATETIME fecha_respuesta "NULL"
    }
    amistades {
        VARCHAR(30) usuario_a PK,FK "quien invitó"
        VARCHAR(30) usuario_b PK,FK "quien aceptó"
        DATETIME desde "DEFAULT CURRENT_TIMESTAMP"
    }
    mensajes_amigos {
        BIGINT id PK "AUTO_INCREMENT"
        VARCHAR(30) remitente FK
        VARCHAR(30) destinatario FK
        TEXT texto
        DATETIME(3) fecha "con milisegundos"
        BOOLEAN entregado "DEFAULT FALSE"
        INT invitacion_grupo "NULL, sin llave foránea"
    }
    grupos {
        INT id PK "AUTO_INCREMENT"
        VARCHAR(50) nombre
        VARCHAR(30) dueno FK "sin ON DELETE CASCADE"
        DATETIME creado_en "DEFAULT CURRENT_TIMESTAMP"
    }
    miembros_grupo {
        INT grupo_id PK,FK
        VARCHAR(30) usuario PK,FK
        DATETIME desde "DEFAULT CURRENT_TIMESTAMP"
    }
    invitaciones_grupo {
        INT id PK "AUTO_INCREMENT"
        INT grupo_id FK
        VARCHAR(30) invitado FK
        VARCHAR(30) invitado_por FK
        ENUM estado "PENDIENTE, ACEPTADA o RECHAZADA"
        DATETIME fecha "DEFAULT CURRENT_TIMESTAMP"
        DATETIME fecha_respuesta "NULL"
    }
    mensajes_grupo {
        BIGINT id PK "AUTO_INCREMENT"
        INT grupo_id FK
        VARCHAR(30) remitente FK
        TEXT texto
        DATETIME(3) fecha "con milisegundos"
    }
    log_eventos {
        BIGINT id PK "AUTO_INCREMENT"
        DATETIME(3) fecha "con milisegundos"
        VARCHAR(30) categoria "RED, ACCESO, GRUPOS..."
        VARCHAR(30) usuario "NULL, sin llave foránea"
        VARCHAR(1000) descripcion
    }

    usuarios ||--o{ invitaciones_amistad : "envía (remitente)"
    usuarios ||--o{ invitaciones_amistad : "recibe (destinatario)"
    usuarios ||--o{ amistades : "invitó (usuario_a)"
    usuarios ||--o{ amistades : "aceptó (usuario_b)"
    usuarios ||--o{ mensajes_amigos : "envía (remitente)"
    usuarios ||--o{ mensajes_amigos : "recibe (destinatario)"
    usuarios ||--o{ grupos : "es dueño"
    usuarios ||--o{ miembros_grupo : "pertenece"
    grupos ||--|{ miembros_grupo : "tiene"
    grupos ||--o{ invitaciones_grupo : "tiene"
    usuarios ||--o{ invitaciones_grupo : "es invitado"
    usuarios ||--o{ invitaciones_grupo : "invita (invitado_por)"
    grupos ||--o{ mensajes_grupo : "contiene"
    usuarios ||--o{ mensajes_grupo : "escribe"
    invitaciones_grupo |o..o{ mensajes_amigos : "se envía como (sin FK)"
```

Notación: `||` exactamente uno, `|o` cero o uno, `|{` uno o más y `o{` cero o más. Las líneas continuas son
llaves foráneas reales; la línea punteada es una relación que el código respeta pero que **no** tiene llave
foránea. Las columnas que no dicen `NULL` son `NOT NULL`.

## Tablas

### `usuarios` — cuentas (`UsuarioDAO`; la usa Acceso y cuentas, integrante 4)
Una fila por cuenta registrada. La llave primaria es el nombre de usuario, por eso no puede haber dos cuentas con
el mismo nombre (y como la comparación no distingue mayúsculas, `Ana` y `ana` cuentan como el mismo).
- `contrasena_hash` y `respuesta_hash` guardan un hash PBKDF2 con sal (`Contrasenas.hash()`), nunca el texto
  original. La pregunta de seguridad sí se guarda en texto, porque hay que mostrársela al usuario para recuperar
  el acceso.
- `intentos_fallidos`, `bloqueado` y `fecha_bloqueo` implementan la regla de los **3 intentos**: el bloqueo queda
  guardado aunque se reinicie el servidor. `ultima_conexion` se actualiza en cada inicio de sesión correcto.
- Es la tabla central: casi todas las demás apuntan a ella.

### `invitaciones_amistad` — solicitudes de amistad (`AmistadDAO`; la usa Amistades, integrante 7)
Cada vez que un usuario invita a otro se crea una fila con `estado = PENDIENTE`. Al responder cambia a `ACEPTADA` o
`RECHAZADA` y se guarda `fecha_respuesta`. Como queda en la base, un usuario desconectado recibe su invitación
cuando vuelve a entrar, aunque el servidor se haya reiniciado.
- Índice `idx_inv_amistad_destino (destinatario, estado)` para buscar rápido las invitaciones pendientes de alguien.

### `amistades` — quién es amigo de quién (`AmistadDAO`; la usa Amistades, integrante 7)
Cada amistad se guarda **una sola vez**: en `usuario_a` quien invitó y en `usuario_b` quien aceptó. Las consultas
buscan la pareja en los dos órdenes. La llave primaria compuesta `(usuario_a, usuario_b)` evita amistades
repetidas, y el índice `idx_amistades_b` acelera la búsqueda por el segundo usuario.

### `mensajes_amigos` — Chat de Amigos (`MensajeAmigoDAO`; la usa Chat de Amigos, integrante 8)
Los mensajes entre amigos **siempre se conservan**, aunque el destinatario esté desconectado.
- `entregado = FALSE` marca los mensajes que el destinatario todavía no recibe; son los que le llegan cuando vuelve a
  conectarse.
- `fecha` es `DATETIME(3)` (con milisegundos) para que los mensajes queden en el orden exacto en que llegaron.
- `invitacion_grupo` se llena cuando el mensaje es una **invitación a un grupo**, que según las instrucciones llega
  por el chat de amigos. Guarda el `id` de `invitaciones_grupo`, pero sin llave foránea (ver abajo).
- Índices: `idx_msg_amigos_conversacion (remitente, destinatario, fecha)` para cargar una conversación en orden e
  `idx_msg_amigos_pendientes (destinatario, entregado)` para encontrar lo que falta entregar.
- Al eliminar una amistad, `AmistadDAO.eliminarAmistad()` borra en la misma transacción la amistad y toda la
  conversación entre los dos.

### `grupos` — grupos de amigos (`GrupoDAO`; la usa Administración de grupos, integrante 9)
Cada grupo tiene un nombre (máximo 50 caracteres) y un **dueño**, que es quien puede invitar, sacar miembros, cambiar
el nombre o borrar el grupo. `GrupoDAO.crear()` inserta el grupo, al dueño como primer miembro y las invitaciones
en una sola transacción.

### `miembros_grupo` — quién pertenece a cada grupo (`GrupoDAO`; la usa Administración de grupos, integrante 9)
Tabla intermedia entre `usuarios` y `grupos`. La llave primaria `(grupo_id, usuario)` evita que alguien esté dos
veces en el mismo grupo. `desde` sirve para saber quién es el miembro más antiguo: si el dueño sale, el grupo pasa a
esa persona. El índice `idx_miembros_usuario` permite buscar rápido los grupos de un usuario.

### `invitaciones_grupo` — invitaciones a grupos (`GrupoDAO`; la usa Administración de grupos, integrante 9)
Funciona igual que las invitaciones de amistad, pero hacia un grupo. Las invitaciones **pendientes cuentan como
integrantes** para la regla del mínimo de 3 personas; si alguien rechaza, es uno menos. Guarda quién fue invitado
(`invitado`) y quién lo invitó (`invitado_por`).
- Índices `idx_inv_grupo_invitado (invitado, estado)` e `idx_inv_grupo_grupo (grupo_id, estado)`.

### `mensajes_grupo` — Chat de Grupos (`MensajeGrupoDAO`; la usa Chat de Grupos, integrante 10)
Historial completo de cada grupo. Quien se une después puede leer todos los mensajes anteriores. El índice
`idx_msg_grupo_grupo (grupo_id, fecha)` permite cargar el historial de un grupo en orden.

### `log_eventos` — bitácora del servidor (`Bitacora`; la usan todos los módulos del servidor)
Cada evento que registra `Bitacora.registrar()` (conexiones, inicios de sesión, cuentas creadas, mensajes,
invitaciones, grupos, errores) se guarda aquí, además de la consola y el archivo `logs/servidor-AAAA-MM-DD.log`. La
ventana del servidor la lee con el botón *Cargar historial completo (BD)*. La descripción se recorta a 1000
caracteres. Índices `idx_log_fecha (fecha)` e `idx_log_usuario (usuario, fecha)` para consultar por fecha o por
usuario.

## Relaciones

### Relaciones de uno a muchos (1 a N)
| Una fila de… | se relaciona con muchas de… | por la columna |
|---|---|---|
| `usuarios` | `invitaciones_amistad` (las que envía y las que recibe) | `remitente`, `destinatario` |
| `usuarios` | `mensajes_amigos` (los que envía y los que recibe) | `remitente`, `destinatario` |
| `usuarios` | `grupos` de los que es dueño | `dueno` |
| `usuarios` | `mensajes_grupo` que escribe | `remitente` |
| `grupos` | `miembros_grupo` (al menos uno: el dueño) | `grupo_id` |
| `grupos` | `invitaciones_grupo` | `grupo_id` |
| `grupos` | `mensajes_grupo` (su historial) | `grupo_id` |

### Relaciones de muchos a muchos (N a M)
| Relación | Tabla intermedia | Significado |
|---|---|---|
| `usuarios` ↔ `usuarios` | `amistades` | Un usuario tiene muchos amigos y puede ser amigo de muchos. Es una relación de la tabla consigo misma. |
| `usuarios` ↔ `usuarios` | `invitaciones_amistad` | Un usuario puede invitar a muchos y recibir invitaciones de muchos; además guarda el estado de cada invitación. |
| `usuarios` ↔ `grupos` | `miembros_grupo` | Un usuario puede estar en muchos grupos y un grupo tiene muchos miembros. |
| `usuarios` ↔ `grupos` | `invitaciones_grupo` | Un usuario puede tener invitaciones a muchos grupos y un grupo puede tener muchas invitaciones. |

## Borrado en cascada (`ON DELETE CASCADE`)
Casi todas las llaves foráneas están declaradas con `ON DELETE CASCADE`. Esto hace posible la instrucción del
profesor *"si elimino mi usuario ocurre un suceso en cascada"*: cuando `UsuarioDAO.eliminar()` borra la fila de
`usuarios`, MySQL borra solo sus invitaciones de amistad, sus amistades, sus mensajes de amigos (enviados y
recibidos), sus membresías, sus invitaciones a grupos y sus mensajes en grupos.

Del mismo modo, cuando se borra un grupo (`GrupoDAO.eliminar()`), se borran en cascada sus miembros, sus
invitaciones y **todo su historial** de mensajes. Así se cumple la regla de que, si un grupo se queda con menos de 3
integrantes, se elimina el grupo junto con su historial.

**La única llave foránea sin cascada es `grupos.dueno`** (`fk_grupos_dueno`). Está así a propósito: un grupo no
debe desaparecer solo porque se borró a su dueño. Por eso, antes de borrar una cuenta, `ManejadorAcceso` llama a
`ManejadorGrupos.cuentaEliminada()`, que pasa cada grupo al miembro más antiguo (o lo elimina si ya no queda
nadie), saca al usuario de sus grupos y pasa las invitaciones que él había enviado a nombre del dueño actual. Solo
después se ejecuta el `DELETE` sobre `usuarios`.

## Columnas sin llave foránea a propósito

### `log_eventos` no tiene ninguna llave foránea
La bitácora es el historial de **todo lo que pasó** en el servidor, así que debe conservarse aunque cambien o se
borren los datos. Si `log_eventos.usuario` apuntara a `usuarios`, al eliminar una cuenta se perderían sus eventos
(con cascada) o no se podría eliminar la cuenta (sin cascada). Además, hay eventos sin usuario (`NULL`), como los de
red o los del arranque del servidor. Por eso `usuario` es solo un texto informativo.

### `mensajes_amigos.invitacion_grupo` no tiene llave foránea
El mensaje de invitación forma parte de la conversación entre dos amigos, que siempre se conserva. Si el grupo se
borra, sus invitaciones desaparecen en cascada, pero el mensaje debe seguir en el chat. Al leer el historial,
`MensajeAmigoDAO` hace un `LEFT JOIN` con `invitaciones_grupo`: si la invitación ya no existe, el mensaje se
muestra sin botones de aceptar o rechazar.

## El Chat de Usuarios no tiene tabla
Según las instrucciones, la conversación que se abre desde la ventana Usuarios es **temporal**: se pierde cuando
uno de los dos cierra sesión. Por eso no se guarda en MySQL. Vive en la memoria del servidor, en el mapa
`conversaciones` de `ManejadorChatUsuarios` (una lista de mensajes por cada pareja `A|B`), y se borra con
`borrarConversacionesDe()` cuando el servidor avisa que alguien se desconectó. Esto también separa los dos
historiales que puede haber con la misma persona: el temporal (Usuarios, en memoria) y el permanente (Amigos, en
`mensajes_amigos`).

## Qué clase usa cada tabla
| Tabla | Clase de acceso (paquete `servidor.bd` o `servidor.log`) | Módulo que la usa |
|---|---|---|
| `usuarios` | `UsuarioDAO` | Acceso y cuentas (4) y Lista global (5) |
| `invitaciones_amistad`, `amistades` | `AmistadDAO` | Amistades (7) y Administración de grupos (9) |
| `mensajes_amigos` | `MensajeAmigoDAO` (y `AmistadDAO` al borrar una amistad) | Chat de Amigos (8) y Amistades (7) |
| `grupos`, `miembros_grupo`, `invitaciones_grupo` | `GrupoDAO` | Administración de grupos (9) y Chat de Grupos (10) |
| `mensajes_grupo` | `MensajeGrupoDAO` | Chat de Grupos (10) |
| `log_eventos` | `Bitacora` | Todos los módulos del servidor |

El script `bd/esquema.sql`, el paquete `servidor.bd` (`BaseDatos` y todos los DAO) y la bitácora
(`servidor.log`) son la parte del integrante 3; los demás módulos no escriben SQL, solo llaman a los métodos de
los DAO. Todas reciben el mismo objeto `BaseDatos`, que se crea una sola vez en `ServidorMain` con los datos de
`servidor.properties`. Cada operación abre y cierra su propia conexión con `BaseDatos.conectar()`, así varios
clientes pueden usar la base al mismo tiempo, y siempre se usa `PreparedStatement` con `?`, nunca texto del usuario
pegado dentro del SQL.
