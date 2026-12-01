# Conclusión — ElliotOnGod

**Integrante 4 — Acceso y cuentas, y laptop del servidor**

En este proyecto me tocó la parte de acceso y cuentas: iniciar sesión, bloquear la cuenta después de tres
intentos fallidos y recuperar el acceso con una pregunta de seguridad. Además, mi laptop fue el servidor del
equipo, así que también me tocó instalar MySQL, correr el servidor y lograr que los demás se conectaran.

Lo primero que aprendí es que en un sistema cliente-servidor el cliente no puede decidir nada importante. Si
la ventana de login revisara la contraseña, cualquiera podría modificar el cliente y entrar. Por eso el
cliente solo manda el usuario y la contraseña, y el servidor es el que la compara contra la base de datos.
También entendí por qué las contraseñas no se guardan tal cual: se guardan como un hash con una sal
diferente para cada cuenta. Así, aunque alguien viera la tabla de usuarios, no podría saber las contraseñas.

Lo que más me hizo pensar fue el bloqueo. Al principio parecía fácil contar los intentos en una variable,
pero si el servidor se reiniciaba el contador se perdía y la cuenta quedaba desbloqueada. Guardar los
intentos y el bloqueo en la base de datos hizo que la regla se cumpliera siempre. Lo mismo con la
recuperación: tuve que pensar que la respuesta de seguridad se escribe distinto a veces (con mayúsculas o
acentos) y que alguien podría intentar adivinarla muchas veces, así que se normaliza y se pausa tras varios
errores.

Ser el servidor del equipo fue lo más complicado y lo más interesante. Tuve que abrir el puerto en el
firewall, encontrar la IP correcta de la laptop en la red y preparar un paquete con el cliente para que mis
compañeros pudieran instalarlo sin NetBeans. Ver en la ventana del servidor cómo cada intento de login, cada
bloqueo y cada mensaje quedaban registrados me ayudó a entender cómo viaja la información de una computadora
a otra.

Me quedo con que la seguridad de un sistema no es una sola pantalla: depende de dónde se valida la
información, cómo se guarda y que las reglas sigan funcionando aunque el servidor se apague y vuelva a
prender.
