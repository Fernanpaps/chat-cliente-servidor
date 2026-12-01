# Diagrama de secuencia: Enviar un mensaje a un usuario conectado

**Integrante 1 — Servidor y comunicación** · ElliotOnGod

Acción: el usuario A le escribe a B, que está conectado. El mensaje viaja de A al servidor, el servidor lo
valida, lo guarda en la conversación temporal y lo reenvía a B.

```mermaid
sequenceDiagram
    actor A as Usuario A
    participant VCA as VentanaChatUsuario (A)
    participant CSA as ConexionServidor (A)
    participant CCA as ConexionCliente de A (hilo)
    participant EN as Enrutador
    participant MCU as ManejadorChatUsuarios
    participant CX as Conexiones
    participant LOG as Bitacora
    participant CCB as ConexionCliente de B
    participant CSB as ConexionServidor (B)
    participant GB as GestorChatsUsuarios (B)
    actor B as Usuario B

    A->>VCA: Escribe "hola" y clic en Enviar
    VCA->>CSA: peticion(MENSAJE_USUARIO {destinatario = B, texto})
    Note over CSA: Agrega idPeticion y envía<br/>en el hilo "envios-servidor"
    CSA->>CCA: writeObject(Mensaje) por el socket TCP
    CCA->>CCA: readObject()
    CCA->>EN: enrutar(conexionA, mensaje)
    EN->>EN: ¿A tiene sesión? Sí
    EN->>EN: setRemitente("A")
    EN->>MCU: mensaje(conexionA, mensaje)
    MCU->>MCU: Valida destinatario, texto y longitud
    MCU->>CX: estaConectado("B")
    CX-->>MCU: true
    MCU->>MCU: Copia con fecha del servidor<br/>y la guarda en la conversación "A|B"
    MCU->>CX: enviarA("B", copia)
    CX->>CCB: enviar(copia)
    CCB->>CSB: writeObject + reset + flush
    CX-->>MCU: true
    MCU->>LOG: registrar("CHAT_USUARIOS", "A", "→ B: hola")
    MCU-->>CCA: OK {fecha, idPeticion}
    CCA-->>CSA: OK
    CSA-->>VCA: Empareja idPeticion (hilo de Swing)
    VCA->>A: Muestra "hola" con la hora del servidor

    CSB->>CSB: Hilo "escucha-servidor" lee MENSAJE_USUARIO
    CSB->>GB: invokeLater: oyente de MENSAJE_USUARIO
    alt B tiene abierto el chat con A
        GB->>B: Agrega el mensaje a la ventana
    else La ventana estaba cerrada
        GB->>GB: abrir("A") y pide HISTORIAL_USUARIO
        GB->>B: Ventana nueva con la conversación y aviso en Notificaciones
    end

    alt B se desconectó antes de enviar
        MCU-->>CCA: ERROR "B no está conectado"
        CCA-->>VCA: No se envió "hola": B no está conectado
    else A no ha iniciado sesión
        EN-->>CCA: ERROR "Primero inicia sesión"
    end
```

## Explicación
1. **Un socket por cliente:** cada computadora tiene una sola conexión TCP con el servidor. Del lado del
   servidor cada conexión es una `ConexionCliente` con su propio hilo que se queda leyendo objetos
   `Mensaje` con `readObject()`.
2. **Enrutamiento:** todo mensaje que llega pasa por el `Enrutador`. Primero revisa que el cliente haya
   iniciado sesión, luego pone el remitente con el usuario de esa conexión (el cliente no puede decir que
   es otro) y por último se lo pasa al manejador registrado para ese tipo de mensaje.
3. **Validación en el servidor:** `ManejadorChatUsuarios` revisa que el mensaje tenga destinatario, que no
   esté vacío ni pase de 2000 caracteres y que B esté conectado. Si algo falla responde `ERROR` y B no
   recibe nada.
4. **Reenvío:** el servidor crea una copia con su propia fecha (así todos ven la misma hora) y sin el
   `idPeticion` de A. `Conexiones` busca la conexión de B y la escribe en su socket. `reset()` hace que cada
   mensaje viaje completo aunque el objeto se reutilice.
5. **Confirmación:** A recibe `OK` con el mismo `idPeticion` que mandó; su `ConexionServidor` empareja la
   respuesta con la petición y la ventana muestra el mensaje enviado.
6. **Recepción sin congelar:** en la computadora de B, el hilo que escucha al servidor recibe el mensaje y
   lo pasa al hilo de Swing. Si el chat con A estaba cerrado, se abre solo con la conversación completa.
7. **Temporal y registrado:** la conversación queda en la memoria del servidor hasta que A o B se
   desconecten. Cada envío queda en la `Bitacora`, que se ve en vivo en la ventana del servidor.
