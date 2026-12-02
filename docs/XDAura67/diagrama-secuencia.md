# Diagrama de secuencia: Mandar un mensaje a un grupo

**Integrante 10 — Chat de Grupos** · XDAura67

Acción: un miembro del grupo escribe un mensaje. El servidor revisa que sea miembro, lo guarda en MySQL y lo
reenvía a cada miembro conectado. Después, un integrante nuevo que acaba de aceptar la invitación abre el chat
y recibe todos los mensajes que se escribieron antes de que entrara.

## 1. Mensaje al grupo

```mermaid
sequenceDiagram
    actor U as Usuario (miembro)
    participant VCG as VentanaChatGrupo
    participant CS as ConexionServidor
    participant SRV as ConexionCliente / Enrutador
    participant MCG as ManejadorChatGrupos
    participant GD as GrupoDAO
    participant MGD as MensajeGrupoDAO
    participant BD as MySQL
    participant CX as Conexiones
    participant OTROS as Miembros conectados

    U->>VCG: Escribe "hola" y clic en Enviar
    VCG->>CS: peticion(MENSAJE_GRUPO {grupo, texto})
    CS->>SRV: writeObject(Mensaje) por el socket TCP
    SRV->>SRV: readObject() · ¿tiene sesión? · setRemitente(U)
    SRV->>MCG: mensaje(conexion, MENSAJE_GRUPO)
    MCG->>MCG: Valida texto (no vacío, máx. 2000)
    MCG->>GD: buscar(grupo)
    GD->>BD: SELECT ... FROM grupos WHERE id = ?
    BD-->>GD: grupo
    MCG->>GD: esMiembro(grupo, U)
    GD->>BD: SELECT 1 FROM miembros_grupo WHERE grupo_id = ? AND usuario = ?
    BD-->>GD: sí
    MCG->>MGD: guardar(grupo, U, "hola")
    MGD->>BD: INSERT INTO mensajes_grupo (grupo_id, remitente, texto)
    BD-->>MGD: id y fecha
    MGD-->>MCG: MensajeGuardado
    MCG->>GD: miembros(grupo)
    GD->>BD: SELECT usuario FROM miembros_grupo WHERE grupo_id = ?
    BD-->>GD: lista de miembros
    loop Cada miembro distinto de U
        MCG->>CX: enviarA(miembro, MENSAJE_GRUPO {grupo, nombre, remitente, texto, fecha})
        alt El miembro está conectado
            CX->>OTROS: writeObject(MENSAJE_GRUPO)
            CX-->>MCG: true
        else Está desconectado
            CX-->>MCG: false (lo leerá en el historial)
        end
    end
    MCG->>MCG: Bitacora.registrar("CHAT_GRUPOS", U, ...)
    MCG-->>SRV: OK {fecha}
    SRV-->>CS: OK {fecha, idPeticion}
    CS-->>VCG: Empareja idPeticion (hilo de Swing)
    VCG->>U: Muestra "hola" con la hora del servidor

    alt U no es miembro (invitación pendiente)
        MCG-->>CS: ERROR "No eres miembro de ese grupo: primero acepta la invitación"
    else El grupo ya no existe
        MCG-->>CS: ERROR "Ese grupo ya no existe"
    else Mensaje vacío o muy largo
        MCG-->>CS: ERROR "El mensaje está vacío" / "El mensaje es muy largo (máximo 2000 caracteres)"
    end
```

## 2. Un integrante nuevo abre el chat y ve el historial

```mermaid
sequenceDiagram
    actor N as Usuario nuevo
    participant VG as VentanaGrupos / GestorChatsGrupos
    participant VCG as VentanaChatGrupo
    participant CS as ConexionServidor
    participant SRV as ConexionCliente / Enrutador
    participant MCG as ManejadorChatGrupos
    participant GD as GrupoDAO
    participant MGD as MensajeGrupoDAO
    participant BD as MySQL

    Note over N,BD: N ya aceptó la invitación (RESPUESTA_GRUPO) y ahora está en miembros_grupo
    N->>VG: Selecciona el grupo y clic en "Abrir chat"
    VG->>VCG: abrir(grupo, nombre) → cargarHistorial()
    VCG->>CS: peticion(HISTORIAL_GRUPO {grupo})
    CS->>SRV: writeObject(Mensaje)
    SRV->>MCG: historial(conexion, HISTORIAL_GRUPO)
    MCG->>GD: buscar(grupo) y esMiembro(grupo, N)
    GD->>BD: SELECT grupos / miembros_grupo
    BD-->>GD: existe y es miembro
    MCG->>GD: miembros(grupo)
    GD-->>MCG: lista de miembros
    MCG->>MGD: historial(grupo, 2000)
    MGD->>BD: SELECT ... FROM mensajes_grupo WHERE grupo_id = ? ORDER BY fecha DESC LIMIT 2000
    BD-->>MGD: mensajes (incluye los de antes de que N entrara)
    MGD-->>MCG: lista del más viejo al más nuevo
    MCG-->>SRV: OK {grupo, nombre, dueno, miembros} + mensajes
    SRV-->>CS: OK
    CS-->>VCG: Respuesta (hilo de Swing)
    VCG->>N: Encabezado con dueño y miembros, y toda la conversación anterior

    alt N todavía no acepta la invitación
        MCG-->>CS: ERROR "No eres miembro de ese grupo: primero acepta la invitación"
        CS-->>VCG: Muestra el error y desactiva el chat
    end
```

## Explicación
1. **Todo pasa por el servidor:** la `VentanaChatGrupo` nunca habla con las computadoras de los demás. Manda un
   `Mensaje` de tipo `MENSAJE_GRUPO` por su único socket TCP; del lado del servidor la `ConexionCliente` lo lee
   en su propio hilo y el `Enrutador` lo entrega a `ManejadorChatGrupos`, que es el módulo registrado para ese
   tipo.
2. **Remitente confiable:** el `Enrutador` pone el remitente con el usuario de la conexión. Así nadie puede
   escribir en un grupo haciéndose pasar por otro miembro.
3. **Solo miembros:** antes de guardar o leer, `ManejadorChatGrupos` pregunta a `GrupoDAO.esMiembro()`. Quien
   solo tiene la invitación pendiente está en `invitaciones_grupo`, no en `miembros_grupo`, así que recibe
   `ERROR` y se le indica que primero acepte. El dueño es miembro desde que creó el grupo, por eso puede
   escribir aunque nadie haya aceptado.
4. **Primero se guarda, después se reparte:** `MensajeGrupoDAO.guardar()` inserta el mensaje en
   `mensajes_grupo` y regresa la fecha que puso MySQL. Con esa fecha se arma el aviso que se manda a cada
   miembro con `Conexiones.enviarA()`. Si un miembro está desconectado no se pierde nada: el mensaje ya quedó
   en la BD.
5. **Confirmación:** el que escribió recibe `OK {fecha}` con el mismo `idPeticion`; su `ConexionServidor`
   empareja la respuesta y la ventana muestra el mensaje con la hora del servidor.
6. **Historial completo para quien entra después:** al abrir el chat se manda `HISTORIAL_GRUPO`. El servidor
   lee los últimos 2000 mensajes del grupo con `MensajeGrupoDAO.historial()` sin filtrar por la fecha en que
   el usuario se unió, por eso un integrante nuevo ve toda la conversación anterior.
7. **Permanencia:** los mensajes se conservan hasta que se borra el grupo. Al borrarlo, el `ON DELETE CASCADE`
   de `mensajes_grupo` elimina también su historial.
8. **Registro:** cada envío queda en la `Bitacora` con la categoría `CHAT_GRUPOS` y el número de miembros
   conectados a los que se entregó; se ve en vivo en la ventana del servidor.
