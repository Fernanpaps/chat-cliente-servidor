# Problemática

## Contexto y necesidad

En un entorno de red local, varias personas necesitan comunicarse mediante una aplicación común. Si cada equipo intercambiara mensajes directamente con los demás, el sistema tendría que resolver por separado el descubrimiento de usuarios, la disponibilidad de cada conexión, la validación de identidad y el almacenamiento de los mensajes. Esa distribución dificulta mantener un comportamiento uniforme: cada cliente tendría que decidir cómo aceptar, reenviar o conservar información, y sería más complejo saber qué ocurrió cuando una conexión falla o una cuenta presenta problemas de acceso.

El proyecto plantea una aplicación de chat cliente-servidor hecha en Java, con interfaces gráficas Swing, comunicación mediante sockets TCP y una base de datos MySQL 8. El reto principal consiste en permitir que varios clientes conectados a la red local intercambien mensajes y administren sus cuentas a través de un punto central. Para ello, el servidor recibe las solicitudes de los clientes, las enruta hacia el módulo correspondiente y controla el acceso a la base de datos. Los clientes no se conectan directamente entre sí ni consultan MySQL: toda operación pasa por el servidor.

## Centralización, control y seguridad

El modelo cliente-servidor ofrece un lugar común desde el cual aplicar las reglas del sistema. Al centralizar el flujo, el servidor puede validar quién está enviando una solicitud, determinar qué acciones están permitidas y coordinar la entrega de mensajes. También permite registrar los eventos y conservar aquellos datos que deben seguir disponibles después de cerrar una sesión o reiniciar el proceso. Esta organización reduce la duplicación de reglas entre equipos y hace que las decisiones de acceso y almacenamiento sean consistentes.

La centralización también es necesaria para proteger las cuentas. El sistema requiere que cada usuario se registre y presente sus credenciales para iniciar sesión. El servidor consulta la cuenta y compara la contraseña con su hash; no necesita guardar la contraseña en texto plano. Si se producen tres intentos fallidos consecutivos, la cuenta queda bloqueada y el estado se conserva en MySQL. El usuario puede solicitar la recuperación mediante la pregunta de seguridad que registró previamente: cuando la respuesta coincide, cambia la contraseña y se desbloquea la cuenta. Estas medidas evitan que el inicio de sesión dependa únicamente de la interfaz del cliente y hacen que la decisión efectiva se aplique en el servidor.

## Conversaciones con distinta duración

El sistema maneja conversaciones con necesidades diferentes. El chat de Usuarios sirve para enviar mensajes a una persona conectada. Su historial es temporal: vive en la memoria del servidor y se elimina cuando el usuario cierra sesión o se desconecta. Esta modalidad responde a una conversación inmediata, pero no promete conservar mensajes para una próxima conexión.

El chat de Amigos está asociado a una relación aceptada y puede recibir mensajes aunque el destinatario no esté conectado. Sus mensajes se guardan en MySQL para que se entreguen o consulten posteriormente; por ello, su historial es permanente mientras se mantenga la conversación. Los chats de grupo también requieren persistencia: sus integrantes pueden consultar el historial guardado, y las reglas de administración del grupo determinan cómo cambian sus miembros y su ciclo de vida. Mantener estas modalidades separadas permite distinguir una charla temporal con alguien conectado de una conversación que debe continuar entre sesiones.

## Registro de actividad y retos técnicos

El servidor necesita un registro central de lo que ocurre para mostrar y conservar actividad relevante. La bitácora registra eventos de acceso, red y otras operaciones del sistema; el proyecto contempla historial visible desde la ventana del servidor y almacenamiento de eventos en la base de datos. El registro facilita seguir la secuencia de acciones y entender, por ejemplo, cuándo una cuenta inició sesión o quedó bloqueada. El servidor también concentra el flujo de mensajes, por lo que debe gestionar correctamente las solicitudes concurrentes y los envíos sin detener las demás conexiones.

Entre los retos de implementación están atender a varios clientes al mismo tiempo, responder con suficiente rapidez para que el intercambio se perciba en tiempo real y evitar que una operación de red o base de datos congele las ventanas. También se debe controlar la carga del servidor: una conexión lenta, demasiados mensajes o historiales extensos podrían consumir hilos, memoria o tiempo de procesamiento. Finalmente, los datos que deben persistir tienen que sobrevivir al cierre y reinicio del servidor, mientras que los datos definidos como temporales deben desaparecer según las reglas del chat. Resolver estas diferencias exige coordinar los mensajes de protocolo, el enrutamiento, las interfaces Swing, la memoria del servidor y las operaciones de MySQL.

## Objetivo general

Desarrollar una aplicación de chat cliente-servidor para que varias personas en una red local puedan comunicarse mediante interfaces gráficas, con autenticación centralizada, control de acceso, registro de actividad y almacenamiento acorde con la duración de cada conversación.

## Objetivos específicos

1. Permitir que los clientes se conecten al servidor mediante sockets TCP y envíen solicitudes que el servidor enrute de forma centralizada.
2. Implementar el registro e inicio de sesión de usuarios, con contraseñas protegidas mediante hash y bloqueo de la cuenta después de tres intentos fallidos.
3. Proporcionar recuperación de acceso con la pregunta de seguridad registrada, cambio de contraseña y desbloqueo de la cuenta.
4. Diferenciar el chat temporal entre usuarios conectados de las conversaciones persistentes entre amigos y en grupos.
5. Registrar en el servidor los eventos relevantes y mantener su historial consultable.
6. Coordinar conexiones y operaciones concurrentes para responder oportunamente sin saturar el servidor y conservar en MySQL la información que debe sobrevivir a los reinicios.
