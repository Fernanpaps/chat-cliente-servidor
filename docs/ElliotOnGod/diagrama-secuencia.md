# Diagrama de secuencia: Tres intentos fallidos, bloqueo y recuperación del acceso

**Integrante 4 — Acceso y cuentas** · ElliotOnGod

Acción: el usuario se equivoca de contraseña tres veces, su cuenta se bloquea en la base de datos,
recupera el acceso contestando su pregunta de seguridad y vuelve a entrar con la contraseña nueva.

```mermaid
sequenceDiagram
    actor U as Usuario
    participant VL as VentanaLogin
    participant VR as VentanaRecuperar
    participant CS as ConexionServidor
    participant EN as Enrutador
    participant MA as ManejadorAcceso
    participant CO as Contrasenas
    participant DAO as UsuarioDAO
    participant BD as MySQL
    participant LOG as Bitacora

    U->>VL: Usuario y contraseña equivocada, clic en Entrar
    VL->>CS: peticion(LOGIN {usuario, contrasena})
    CS->>EN: Mensaje LOGIN {idPeticion}
    EN->>MA: login()
    MA->>DAO: buscar(usuario)
    DAO->>BD: SELECT * FROM usuarios WHERE usuario = ?
    BD-->>DAO: fila (bloqueado = FALSE)
    MA->>CO: verificar(contrasena, contrasena_hash)
    CO-->>MA: false
    MA->>DAO: registrarFallo(usuario)
    DAO->>BD: UPDATE usuarios SET intentos_fallidos = intentos_fallidos + 1
    DAO-->>MA: 1
    MA->>LOG: "Contraseña incorrecta (intento 1 de 3)"
    MA-->>CS: ERROR "Te quedan 2 intentos."
    CS-->>VL: Muestra el error y borra la contraseña

    Note over U,LOG: El 2do intento es igual y responde "Te queda 1 intento."

    U->>VL: 3er intento con contraseña equivocada
    VL->>CS: peticion(LOGIN)
    CS->>EN: LOGIN
    EN->>MA: login()
    MA->>DAO: buscar(usuario)
    MA->>CO: verificar()
    CO-->>MA: false
    MA->>DAO: registrarFallo(usuario)
    DAO-->>MA: 3
    MA->>DAO: bloquear(usuario)
    DAO->>BD: UPDATE usuarios SET bloqueado = TRUE, fecha_bloqueo = NOW()
    MA->>LOG: "Cuenta BLOQUEADA tras 3 intentos fallidos"
    MA-->>CS: ERROR {motivo = CUENTA_BLOQUEADA}
    CS-->>VL: Muestra el error
    VL->>U: "¿Quieres recuperar el acceso ahora?"

    U->>VL: Sí
    VL->>VR: Abre "Recuperar acceso" con el usuario escrito
    VR->>CS: peticion(RECUPERAR_ACCESO {paso = pregunta, usuario})
    CS->>EN: RECUPERAR_ACCESO
    EN->>MA: recuperar()
    MA->>DAO: buscar(usuario)
    DAO->>BD: SELECT * FROM usuarios WHERE usuario = ?
    MA-->>CS: OK {pregunta}
    CS-->>VR: Muestra la pregunta de seguridad

    U->>VR: Respuesta, contraseña nueva y confirmación
    VR->>VR: ReglasCuenta.validarContrasena() y revisa que coincidan
    VR->>CS: peticion(RECUPERAR_ACCESO {paso = cambiar, respuesta, contrasena})
    CS->>EN: RECUPERAR_ACCESO
    EN->>MA: recuperar()
    MA->>MA: ReglasCuenta.normalizarRespuesta(respuesta)
    MA->>CO: verificar(respuesta, respuesta_hash)
    CO-->>MA: true
    MA->>CO: hash(contrasena nueva)
    MA->>DAO: cambiarContrasena(usuario, hash)
    DAO->>BD: UPDATE usuarios SET contrasena_hash = ?
    MA->>DAO: desbloquear(usuario)
    DAO->>BD: UPDATE usuarios SET bloqueado = FALSE, fecha_bloqueo = NULL, intentos_fallidos = 0
    MA->>LOG: "Acceso recuperado: contraseña cambiada y cuenta desbloqueada"
    MA-->>CS: OK
    CS-->>VR: "Listo. Tu contraseña cambió y tu cuenta está desbloqueada."
    VR->>VL: Regresa al login con el usuario escrito

    U->>VL: Contraseña nueva, clic en Entrar
    VL->>CS: peticion(LOGIN)
    CS->>EN: LOGIN
    EN->>MA: login()
    MA->>CO: verificar()
    CO-->>MA: true
    MA->>DAO: registrarConexion(usuario)
    DAO->>BD: UPDATE usuarios SET intentos_fallidos = 0, ultima_conexion = NOW()
    MA->>LOG: "Inicio de sesión correcto"
    MA-->>CS: OK {usuario}
    CS-->>VL: Abre Usuarios, Amigos y Grupos

    alt Respuesta de seguridad incorrecta
        MA-->>CS: ERROR "La respuesta de seguridad no es correcta"
        Note over MA: A las 5 seguidas pausa la recuperación 10 minutos
    else Intenta entrar sin recuperar (cuenta bloqueada)
        MA-->>CS: ERROR {motivo = CUENTA_BLOQUEADA} aunque la contraseña sea correcta
    end
```

## Explicación
1. **Todo lo decide el servidor:** el cliente solo manda el usuario y la contraseña en un `LOGIN`. El
   `Enrutador` lo pasa a `ManejadorAcceso`, que es el único que consulta MySQL con `UsuarioDAO`.
2. **Contraseñas con hash:** `Contrasenas.verificar()` calcula el PBKDF2 de lo que escribió el usuario con
   la sal guardada y lo compara con `contrasena_hash`. La contraseña real nunca está en la BD.
3. **Conteo de fallos en la BD:** cada fallo hace un `UPDATE` que suma 1 a `intentos_fallidos` y el DAO
   regresa el total. Con 1 o 2 el servidor dice cuántos intentos quedan.
4. **Bloqueo:** al llegar a 3, `bloquear()` guarda `bloqueado = TRUE` y la fecha. Como queda en la BD, el
   bloqueo sigue aunque se reinicie el servidor, y ya no se puede entrar ni con la contraseña correcta. El
   `ERROR` lleva `motivo = CUENTA_BLOQUEADA` para que el cliente ofrezca recuperar el acceso.
5. **Recuperación en dos pasos:** primero se pide la pregunta de seguridad (`paso = pregunta`) y luego se
   manda la respuesta con la contraseña nueva (`paso = cambiar`). La respuesta se normaliza (sin
   mayúsculas, acentos ni espacios de más) y se compara contra su hash.
6. **Desbloqueo:** si la respuesta es correcta, el servidor guarda el hash de la contraseña nueva y
   `desbloquear()` regresa `bloqueado`, `fecha_bloqueo` e `intentos_fallidos` a su estado inicial.
7. **Log:** cada paso queda en la `Bitacora` (consola, archivo, ventana del servidor y tabla `log_eventos`),
   así se puede seguir quién falló, cuándo se bloqueó y cuándo recuperó el acceso.
