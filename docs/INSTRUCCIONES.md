# Instrucciones del proyecto (profesor)

Copia de las instrucciones tal como las dio el profesor, y abajo cómo las cumple
el sistema. Antes de la entrega hay que revisar cada punto.

## Entrega
- REQUISITO DE ENTREGA: Que el programa permita enviar un mensaje entre dos usuarios en dos equipos de cómputo distintos — MÍNIMO PARA QUE NOS CALIFIQUE EL PROGRAMA.
- DOS EQUIPOS: Mitad y mitad del salón.
- El sistema trabaja bajo el modelo cliente-servidor. Uno es server y todos los demás clientes.
- PARA CALIFICAR EL DÍA DE LA ENTREGA, EL EQUIPO SÍ O SÍ TIENE QUE ESTAR COMPLETO.
- UNA SOLA OPORTUNIDAD DE ENTREGA.
- Cuando se califique a un equipo, el otro no va a estar, por igualdad de condiciones.
- El programa tiene documentación, preferiblemente que cada quién haga su parte de lo que le correspondió hacer.

## Requisitos del sistema
- TODO ES CON INTERFACES GRÁFICAS.
- Un modelo cliente-servidor.
- Si quiero mandar un mensaje siendo c1 a c3, el servidor tendrá todo el flujo de información del sistema. Todo pasa por el servidor.
- Tener cuidado con que el servidor se sature.
- Necesito que estén registrados; para que estén conectados necesitan sus respectivas credenciales.
- El servidor tendrá una base de datos.
- PREFERIBLEMENTE UNA VENTANA DE NOTIFICACIONES.
- Si intento acceder en tres ocasiones y las tres fallo, bloqueas el usuario o te imaginas que no está registrado y lo envías al formulario de registro.
- En cualquier momento el usuario puede recuperar su acceso (el equipo tiene que definir el medio).
- La información que pida para recuperar el acceso es información que el usuario haya dado previamente.
- Una vez que sea exitoso el acceso, al usuario le aparecerán tres tipos de ventana:

### Ventana 1 — Usuarios
Listado de todos los usuarios registrados, dividido en conectados y desconectados. El estatus es automático y muestra en tiempo real cuando alguien se conecta y desconecta. Desde esta ventana puedo seleccionar un conectado y mandarle mensaje (solo a los conectados). Si el conectado se desconecta, se pierde el historial de la conversación. Desconectar es CERRAR SESIÓN. NOTA: una cosa es "cerré mi ventana" y otra es "cerré la sesión".

### Ventana 2 — Amigos
Lo mismo que la ventana uno, pero con usuarios que yo selecciono. Para seleccionar un amigo es en la ventana uno. Al seleccionarlo le llega una invitación; si la acepta, se mueve a amigos, pero sigue en la primera lista (la primera es de TODOS LOS USUARIOS). Diferencia: puedo mandar mensaje al amigo esté conectado o no, y cuando se conecte le llega. Los mensajes de la ventana dos SIEMPRE se conservan. Si le mando mensaje a mi amigo desde la ventana uno, ese se elimina (viene de la ventana uno). Puedo agregar, rechazar y eliminar amigos. Si doy de baja un amigo, se elimina la conversación permanente de la ventana dos. Puedo tener dos conversaciones diferentes con la misma persona según de dónde provenga (ventana uno o dos): dos historiales.

### Ventana 3 — Grupos
Grupos de amigos. Se selecciona a los usuarios AMIGOS a invitar desde la ventana tres. Los mensajes del grupo SIEMPRE se conservan. Si alguien se une, tiene acceso a todo el historial. El dueño puede agregar amigos, eliminar amigos, cambiar el nombre del grupo o eliminar el grupo completo. Para crear el grupo debe tener mínimo tres integrantes incluyendo al dueño. Cada usuario puede salirse del grupo. Si alguien se sale y se incumple la regla de las tres personas, el sistema elimina el grupo, incluyendo el historial. Las invitaciones pendientes se toman como usuarios activos; si la rechazan es uno menos. El grupo se crea desde que invito a las dos personas necesarias además de mí. Mientras se unen, puedo enviar mensajes aunque solo esté yo. La invitación al grupo se envía en el chat de amigos.

### Servidor
- Hay una ventana de historial de todo lo que pasó en el servidor, que muestra el servidor.
- El servidor puede ver todo.
- Si elimino mi usuario ocurre un suceso en cascada.

## Cómo lo cumple el sistema

| Instrucción | Cómo se cumple |
|---|---|
| Interfaces gráficas | Cliente y servidor son ventanas Swing |
| Todo pasa por el servidor | Los clientes solo hablan con el servidor por sockets; el servidor reenvía todo |
| No saturar el servidor | Un hilo por cliente, envíos sin bloquear, límite de 2000 caracteres por mensaje e historiales con tope |
| Registro y credenciales | Ventanas de login y registro; contraseñas guardadas con hash PBKDF2 |
| Base de datos | MySQL, solo la usa el servidor (`bd/esquema.sql`) |
| Ventana de notificaciones | Botón "Notificaciones" en la ventana 1 |
| 3 intentos fallidos | La cuenta se bloquea y queda bloqueada en la BD |
| Recuperar acceso | Pregunta de seguridad elegida al registrarse; desbloquea y cambia la contraseña |
| Tres ventanas al entrar | Se abren Usuarios, Amigos y Grupos |
| Ventana 1 | Conectados/desconectados en tiempo real; "Enviar mensaje" solo a conectados; chat temporal que se borra al cerrar sesión |
| Ventana 2 | Amigos se agregan desde la ventana 1; mensajes guardados aunque esté desconectado; al eliminar el amigo se borra la conversación |
| Dos historiales | Chat de Usuarios (memoria) y Chat de Amigos (BD) son independientes |
| Ventana 3 | Solo se invita a amigos; mínimo 3 contando invitaciones pendientes; historial completo para quien entra; el dueño administra |
| Invitación por chat de amigos | La invitación llega como mensaje en el chat de amigos con botones Aceptar/Rechazar |
| Ventana del servidor | Log en vivo de todo (incluido el texto de los mensajes) e historial completo desde la BD |
| Eliminar usuario en cascada | "Eliminar mi cuenta": borra amistades, mensajes e invitaciones y aplica las reglas de sus grupos |
