# Descripción del sistema

## ¿Qué es el sistema?

Chat cliente-servidor es una aplicación de mensajería para una red local. Permite que varias personas se comuniquen desde sus equipos mediante una interfaz gráfica sencilla, mientras un servidor central coordina las conexiones, registra los eventos y conserva la información importante en una base de datos.

El sistema está pensado para un salón de clases, una oficina o un laboratorio donde los equipos comparten una misma red. No requiere conexión a internet para que los clientes se comuniquen: basta con que puedan conectarse al equipo donde se ejecuta el servidor.

## ¿Para quién está pensado?

Está dirigido a grupos que necesitan comunicarse dentro de una red local de manera organizada. Cada persona utiliza su propia cuenta y dispone de tres espacios principales: la lista general de usuarios, la lista de amigos y los grupos de amigos. Esta separación permite distinguir las conversaciones rápidas de las conversaciones que deben conservarse.

El servidor es el punto central: los clientes no se conectan directamente entre sí. Toda la información pasa por el servidor, que controla las cuentas, la disponibilidad de los usuarios, los mensajes y las notificaciones.

## Problema que resuelve

En una comunicación local puede ser difícil saber quién está disponible, mantener conversaciones separadas o recuperar mensajes recibidos mientras se estaba ausente. También existe el riesgo de que la información se pierda al cerrar una ventana o al reiniciar un equipo.

La aplicación responde a estas necesidades mediante cuentas personales, una lista actualizada de usuarios conectados y desconectados, notificaciones y conversaciones persistentes entre amigos y en grupos. Así, una persona puede enviar un mensaje importante a un amigo aunque este no esté conectado; el sistema lo conserva para entregarlo cuando vuelva a entrar.

## Funciones principales

### Cuentas seguras y recuperación de acceso

Cada usuario debe registrarse e iniciar sesión con sus credenciales. La aplicación controla los intentos fallidos: tras tres intentos incorrectos, la cuenta queda bloqueada. El usuario puede recuperar el acceso mediante la pregunta de seguridad definida al registrarse y, si la respuesta es correcta, establecer una nueva contraseña.

### Lista de usuarios en tiempo real y chat temporal

La primera ventana muestra a todos los usuarios registrados, separados entre conectados y desconectados. El estado cambia automáticamente cuando alguien inicia o cierra sesión. Desde esta lista es posible enviar mensajes rápidos a un usuario conectado. Estas conversaciones son temporales y se eliminan al cerrar sesión, por lo que están pensadas para intercambios inmediatos.

### Amigos y chat permanente

Desde la lista general se puede enviar una invitación de amistad. La persona invitada puede aceptarla o rechazarla, incluso si la invitación se creó cuando estaba desconectada. Una vez aceptada, ambos usuarios aparecen en la ventana de amigos.

El chat de amigos conserva la conversación en el servidor. Un usuario puede escribir aunque su amigo no esté conectado; el mensaje queda guardado y se muestra cuando el destinatario inicia sesión. Esta característica también protege las invitaciones pendientes y los mensajes ante un reinicio del servidor. Si un usuario elimina a un amigo, el sistema elimina la relación y la conversación permanente entre ambos, manteniendo el control de la privacidad del historial.

### Grupos de amigos con historial completo

Los usuarios pueden crear grupos con sus amigos para mantener conversaciones compartidas. Un grupo requiere al menos tres integrantes, contando al dueño y las invitaciones pendientes necesarias. Las invitaciones de grupo se comunican a través del chat de amigos y cada invitado puede aceptarlas o rechazarlas.

Los mensajes del grupo se conservan siempre. Cuando una persona se incorpora, puede consultar el historial completo del grupo. El dueño puede agregar o eliminar miembros, cambiar el nombre y eliminar el grupo; además, cada integrante puede salir por cuenta propia. Si al salir una persona ya no se cumple el mínimo de integrantes, el sistema elimina el grupo y su historial.

### Notificaciones y registro del servidor

La aplicación cuenta con una ventana de notificaciones para avisar sobre eventos relevantes, como mensajes de amigos recibidos durante una desconexión. El servidor también mantiene una bitácora de conexiones, mensajes, amistades, grupos y otros sucesos. La ventana del servidor permite consultar este registro y supervisar la actividad del sistema.

## Ventajas para el usuario

La principal ventaja es que toda la operación está centralizada. El servidor administra las cuentas, recibe y distribuye la información, y conserva los datos que no deben perderse. Las invitaciones de amistad, los chats de amigos y los grupos con su historial permanecen disponibles aunque una persona se desconecte o el servidor se reinicie.

La aplicación también separa con claridad las conversaciones temporales de las permanentes. El chat rápido de la lista global sirve para comunicarse con personas conectadas, mientras que el chat de amigos asegura la entrega y conservación de los mensajes. Finalmente, al funcionar en una red local, ofrece comunicación entre equipos sin depender de una conexión a internet.
