# Conclusión — ElliotOnGod

**Integrante 1 — Servidor y comunicación, y laptop del servidor**

En este proyecto me tocó la base de todo el sistema: el servidor y la forma en que se comunican los
clientes con él. Además, mi laptop fue el servidor del equipo, así que también me tocó instalar MySQL,
correr el servidor y lograr que los demás se conectaran desde sus computadoras.

Lo primero que entendí es qué significa realmente "cliente-servidor". Al principio pensaba que un mensaje
de un compañero a otro iba directo entre sus computadoras, pero en nuestro sistema nunca es así: el
mensaje llega al servidor, el servidor revisa quién lo manda, si el otro está conectado y si el mensaje es
válido, y solo entonces lo reenvía. Eso le da al servidor el control de todo: puede validar, guardar,
registrar en el log y evitar que alguien se haga pasar por otro, porque el remitente lo pone el servidor y
no el cliente.

Lo más difícil fue trabajar con sockets e hilos. Un servidor que atiende a un solo cliente es sencillo,
pero el nuestro tenía que atender a todo el salón al mismo tiempo, así que cada cliente tiene su propio
hilo. Aprendí que varios hilos pueden querer escribirle al mismo cliente a la vez y que eso se tiene que
sincronizar, y también detalles que no sabía, como que el `ObjectOutputStream` debe crearse antes que el
de entrada o la conexión se queda trabada, o que hay que hacer `reset()` para que los objetos viajen
completos. Diseñar el `Enrutador` me ayudó a que los demás módulos (amigos, grupos, acceso) solo
registraran qué hacer con su tipo de mensaje sin tocar la parte de red.

Ser el servidor del equipo fue lo más práctico: abrir el puerto 5000 en el firewall, encontrar la IP
correcta de mi laptop en la red de la escuela y preparar un paquete con el cliente para que mis compañeros
lo pudieran instalar sin NetBeans. Ver en la ventana del servidor cómo aparecía cada conexión y cada
mensaje de una laptop a otra fue cuando entendí cómo viaja la información en una red.

Me quedo con que la comunicación es lo que une todo el proyecto: si el servidor no es estable y no
reparte bien los mensajes, ninguna otra parte del chat funciona, por más bien hecha que esté.
