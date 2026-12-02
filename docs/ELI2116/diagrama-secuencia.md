# Diagrama de secuencia: Registro de una cuenta

**Integrante 3 — Base de datos y registro del servidor** · ELI2116

Acción: un usuario nuevo llena el formulario de **Crear cuenta** con el nombre `ana`. El cliente manda la
petición `REGISTRO` al servidor, el servidor valida los datos, guarda la contraseña y la respuesta como hash en
MySQL, anota el evento en la bitácora, responde `OK` y avisa con `USUARIO_CREADO` a todos los usuarios
conectados.

```mermaid
sequenceDiagram
    actor U as Usuario nuevo
    participant VR as VentanaRegistro
    participant CS as ConexionServidor
    participant CC as ConexionCliente (hilo)
    participant EN as Enrutador
    participant MA as ManejadorAcceso
    participant PW as Contrasenas
    participant DAO as UsuarioDAO
    participant DB as MySQL
    participant LOG as Bitacora
    participant MP as ManejadorPresencia
    participant CX as Conexiones
    participant VP as VentanaPrincipal (otros usuarios)

    U->>VR: Llena usuario, contraseña (2 veces),<br/>pregunta y respuesta, y da clic en "Crear cuenta"
    VR->>VR: ReglasCuenta.validarUsuario(), validarContrasena(),<br/>¿coinciden?, validarPregunta()
    VR->>CS: peticion(REGISTRO {usuario, contrasena, pregunta, respuesta})
    Note over CS: Agrega idPeticion y envía<br/>en el hilo "envios-servidor"
    CS->>CC: writeObject(Mensaje) por el socket TCP
    CC->>CC: readObject()
    CC->>EN: enrutar(conexion, mensaje)
    EN->>EN: Sin sesión: ¿REGISTRO está en<br/>PERMITIDOS_SIN_SESION? Sí
    EN->>MA: registro(conexion, mensaje)
    MA->>MA: limpio() y valida otra vez con ReglasCuenta
    MA->>PW: hash(contrasena)
    PW-->>MA: "pbkdf2$100000$sal$hash"
    MA->>PW: hash(ReglasCuenta.normalizarRespuesta(respuesta))
    PW-->>MA: "pbkdf2$100000$sal$hash"
    MA->>DAO: crear(usuario, contrasenaHash, pregunta, respuestaHash)
    DAO->>DB: BaseDatos.conectar() e<br/>INSERT INTO usuarios (...) VALUES (?, ?, ?, ?)

    alt El nombre de usuario no existía
        DB-->>DAO: 1 fila insertada
        DAO-->>MA: true
        MA->>LOG: registrar("ACCESO", "ana", "Cuenta creada desde IP:puerto")
        Note over LOG: Consola y ventana del servidor al instante
        LOG-)DB: Hilo "bitacora": archivo del día e<br/>INSERT INTO log_eventos
        MA->>CC: responderOk(mensaje)
        CC-->>CS: OK {respuestaA = REGISTRO, idPeticion}
        CS-->>VR: Empareja idPeticion (hilo de Swing)
        VR->>U: "Cuenta ana creada. Ya puedes iniciar sesión."<br/>y VentanaLogin.setUsuario("ana")
        MA->>MP: oyente alCrearCuenta: cuentaNueva("ana")
        MP->>LOG: registrar("PRESENCIA", "ana",<br/>"Aparece en la lista global (cuenta nueva)")
        MP->>CX: enviarATodos(USUARIO_CREADO {usuario = "ana"})
        CX->>VP: USUARIO_CREADO por el socket de cada conectado
        VP->>VP: Agrega "ana" a Desconectados<br/>(orden alfabético)
    else El usuario ya existe (llave primaria repetida)
        DB-->>DAO: SQLIntegrityConstraintViolationException
        DAO-->>MA: false
        MA->>CC: responderError(mensaje, "El usuario ana ya existe, elige otro")
        CC-->>CS: ERROR {texto, idPeticion}
        CS-->>VR: Empareja idPeticion (hilo de Swing)
        VR->>U: Muestra el error en rojo y reactiva el botón
    end

    opt Datos inválidos en el servidor
        MA-->>CC: ERROR con el texto de ReglasCuenta (no toca la BD)
    end
    opt Falla MySQL
        DAO--xEN: SQLException
        EN-->>CC: ERROR "Error interno del servidor"
    end
```

## Explicación
1. **Validación doble:** `VentanaRegistro` revisa los datos con `ReglasCuenta` para avisar al momento (y además
   que las dos contraseñas coincidan). Aun así, el servidor no confía en el cliente: `ManejadorAcceso.registro()`
   vuelve a validar con las mismas reglas, porque `ReglasCuenta` está en el módulo `comun` y lo usan los dos lados.
2. **Registro sin sesión:** la conexión todavía es anónima. El `Enrutador` solo deja pasar `LOGIN`, `REGISTRO` y
   `RECUPERAR_ACCESO` en ese estado; cualquier otro tipo recibe *"Primero inicia sesión"*.
3. **Hash de la contraseña y de la respuesta:** `Contrasenas.hash()` genera una sal aleatoria de 16 bytes y
   aplica PBKDF2 con HMAC-SHA256 y 100 000 iteraciones. El resultado se guarda como texto con el formato
   `pbkdf2$iteraciones$sal$hash`, así que en la base nunca queda la contraseña real. La respuesta de seguridad
   se normaliza antes (sin acentos, minúsculas, sin espacios de más) para que al recuperar el acceso no importe
   cómo se escriba.
4. **Inserción en MySQL:** `UsuarioDAO.crear()` abre su propia conexión con `BaseDatos.conectar()` y usa un
   `PreparedStatement` con `?`, de modo que el texto del usuario nunca se mete directo en el SQL. Las columnas
   `intentos_fallidos`, `bloqueado` y `creado_en` toman su valor por defecto.
5. **Usuario repetido:** la columna `usuario` es la llave primaria de la tabla. Si el nombre ya existe, MySQL
   rechaza el `INSERT` con una violación de restricción; el DAO la convierte en `false` y el servidor responde
   `ERROR` sin modificar la cuenta que ya estaba.
6. **Bitácora:** `Bitacora.registrar()` imprime la línea en la consola y la manda a la ventana del servidor en ese
   momento. Escribir el archivo `logs/servidor-AAAA-MM-DD.log` y la fila de `log_eventos` lo hace un hilo aparte
   (`bitacora`), así que el cliente no espera a que termine (flecha asíncrona del diagrama).
7. **Respuesta al cliente:** el `OK` lleva el mismo `idPeticion` que mandó el cliente. `ConexionServidor` lo
   empareja con la petición pendiente y ejecuta la respuesta en el hilo de Swing: muestra el aviso, cierra la
   ventana de registro y deja el nombre escrito en la ventana de inicio de sesión. El usuario **no** queda
   conectado; para entrar debe iniciar sesión.
8. **Aviso a todos:** después del `OK`, `ManejadorAcceso` avisa a sus oyentes de cuenta nueva.
   `ManejadorPresencia` manda `USUARIO_CREADO` a cada usuario con sesión iniciada, y su `VentanaPrincipal` agrega la
   cuenta en **Desconectados** sin recargar la lista. El cliente que se registró no recibe este aviso porque
   todavía no tiene sesión.
9. **Errores:** si MySQL falla, la `SQLException` sube hasta el `Enrutador`, que la anota en la bitácora y responde
   *"Error interno del servidor"*; el hilo de ese cliente y los demás clientes siguen funcionando.
