# Crear un grupo e invitar amigos

**Actor principal:** usuario con sesión iniciada (propietario del grupo). **Actores secundarios:** amigos invitados.

**Descripción.** El usuario crea un espacio de conversación grupal e invita a personas de su lista de amigos. El sistema administra las invitaciones y conserva el grupo mientras cumpla el mínimo de integrantes, incluyendo invitaciones pendientes.

**Precondiciones.** El usuario tiene una sesión válida, conexión con el servidor y al menos dos amigos disponibles para seleccionar como invitados.

## Flujo principal

1. El usuario accede a VentanaGrupos y abre DialogoCrearGrupo para indicar el nombre del grupo y seleccionar al menos dos amigos.
2. El cliente, mediante GestorGrupos y su conexión con el servidor, solicita la creación mediante CREAR_GRUPO.
3. ManejadorGrupos procesa la petición y comprueba con AmistadDAO.sonAmigos() la amistad con cada invitado. El propietario y los invitados deben sumar al menos tres personas.
4. GrupoDAO.crear() registra el grupo. Las invitaciones pendientes se consideran para el mínimo de integrantes.
5. ManejadorChatAmigos.enviarInvitacionGrupo() distribuye las invitaciones mediante el chat de amigos. El servidor confirma la operación con OK.
6. Cada invitado puede aceptar o rechazar su invitación. Al aceptar, pasa a formar parte del grupo.

## Flujos alternos

- Si no se seleccionan al menos dos amigos o alguna amistad no es válida, la creación no cumple las condiciones y se rechaza.
- Si un invitado rechaza o un integrante sale y el total de miembros e invitaciones pendientes queda por debajo de tres, el sistema elimina el grupo y su historial.
- El propietario puede invitar a más amigos, retirar integrantes, cambiar el nombre o eliminar el grupo. Cualquier integrante puede salir.

**Postcondiciones.** Si la creación tiene éxito, el grupo queda registrado y los amigos reciben sus invitaciones. Si no se mantiene el mínimo requerido, el grupo deja de existir junto con su historial.

```mermaid
flowchart TD
    U[Usuario propietario] --> C([Crear grupo])
    C --> I([Seleccionar e invitar amigos])
    I --> A[Amigo invitado]
    A --> R([Aceptar o rechazar invitación])
    U --> M([Administrar grupo])
    A --> S([Salir del grupo])
    R --> V{¿Se mantiene el mínimo de tres?}
    S --> V
    V -->|No| E([Eliminar grupo e historial])
    V -->|Sí| P([Conservar grupo])
```
