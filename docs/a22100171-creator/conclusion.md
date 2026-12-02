# Conclusión

Revisé la estructura y el funcionamiento del chat cliente-servidor para documentar el proceso de agregar amigos y enviar mensajes, incluyendo la persistencia de invitaciones y conversaciones cuando un usuario está desconectado. También elaboré la descripción general del sistema desde la perspectiva de un cliente.

Comprendí cómo se coordinan las ventanas de Swing, las conexiones TCP, los manejadores del servidor y la base de datos MySQL para gestionar amistades, mensajes e historial. Aprendí la importancia de guardar los mensajes pendientes para entregarlos cuando el destinatario vuelve a conectarse.

Lo más complejo fue identificar el flujo completo de cada acción entre cliente, servidor y base de datos, especialmente diferenciar los tipos de mensaje y verificar qué información permanece guardada tras una desconexión o reinicio. Lo resolví revisando las clases, los DAO y el esquema de la base de datos.
