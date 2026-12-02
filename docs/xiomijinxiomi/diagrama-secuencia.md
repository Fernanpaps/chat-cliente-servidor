# Creación de un grupo e invitación de amigos

## Solicitud de creación

```mermaid
sequenceDiagram
    actor U as Usuario
    participant V as VentanaGrupos / DialogoCrearGrupo
    participant C as ConexionServidor
    participant S as ConexionCliente / Enrutador
    participant M as ManejadorGrupos
    participant A as AmistadDAO
    participant G as GrupoDAO
    participant B as MySQL
    participant H as ManejadorChatAmigos
    participant I as Cliente invitado
    U->>V: Indicar nombre y seleccionar amigos
    V->>C: Solicitar creación mediante GestorGrupos
    C->>S: CREAR_GRUPO
    S->>M: crear()
    loop Por cada invitado
        M->>A: sonAmigos()
        A->>B: Consultar amistad
        B-->>A: Resultado
        A-->>M: Validación
    end
    alt Solicitud válida y mínimo de tres
        M->>G: crear()
        G->>B: Registrar grupo e invitaciones
        B-->>G: Resultado
        G-->>M: Grupo creado
        loop Por cada invitado
            M->>H: enviarInvitacionGrupo()
            H-->>I: Invitación por chat de amigos
        end
        M-->>S: OK
        S-->>C: OK
        C-->>V: Confirmar creación
    else Solicitud inválida
        M-->>S: ERROR
        S-->>C: ERROR
        C-->>V: Mostrar error
    end
```

La solicitud se procesa en el servidor, que verifica las relaciones de amistad antes de registrar el grupo. Las invitaciones aparecen en el chat de amigos con opciones para responder. El cliente no accede directamente a MySQL.

## Flujo alterno: rechazo de una invitación

```mermaid
sequenceDiagram
    actor U as Amigo invitado
    participant V as Ventana de chat de amigos
    participant C as ConexionServidor
    participant S as ConexionCliente / Enrutador
    participant M as ManejadorGrupos
    participant G as GrupoDAO
    participant B as MySQL
    U->>V: Rechazar invitación
    V->>C: Enviar respuesta
    C->>S: RESPUESTA_GRUPO (aceptar = false)
    S->>M: Procesar rechazo
    M->>G: Actualizar invitación y comprobar integrantes
    G->>B: Actualizar y consultar registros
    B-->>G: Resultado
    G-->>M: Total de miembros y pendientes
    alt Quedan menos de tres
        M->>G: eliminar()
        G->>B: Eliminar grupo e historial asociado
        B-->>G: Resultado
    else Se mantiene el mínimo
        Note over M,G: El grupo permanece activo
    end
    M-->>S: OK
    S-->>C: OK
    C-->>V: Confirmar respuesta
```

El rechazo reduce el total considerado para conservar el grupo. Por ejemplo, si inicialmente hay un propietario y dos invitados pendientes, el rechazo de uno deja únicamente dos personas contabilizadas y provoca la eliminación del grupo y su historial.
