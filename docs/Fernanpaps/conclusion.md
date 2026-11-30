# Conclusión — Fernanpaps

**Integrante 2 — Cliente y conexión compartida, y coordinación del repositorio**

En este proyecto me tocó la parte del cliente que se conecta con el servidor y coordinar el trabajo del
equipo en GitHub. Al principio pensé que lo más difícil iba a ser programar el chat, pero me di cuenta de
que un sistema cliente-servidor depende de que todas las partes se pongan de acuerdo: el formato de los
mensajes, quién guarda qué en la base de datos y cómo se avisa a los demás cuando algo cambia.

Lo que más aprendí de mi parte fue por qué la conexión del cliente tiene que trabajar con hilos. Si la
ventana se quedara esperando la respuesta del servidor, se congelaría cada vez que alguien manda un
mensaje. Separar un hilo que escucha, otro que envía y entregar todo en el hilo de Swing hizo que las tres
ventanas se actualizaran solas cuando alguien se conecta, escribe o manda una invitación. También entendí
la idea principal del proyecto: el cliente nunca habla directo con otro cliente ni con la base de datos,
todo pasa por el servidor.

Como responsable del repositorio aprendí a trabajar con ramas, Pull Requests y revisiones: nadie subía
directo a `main` y cada cambio se probaba antes de aceptarlo. En las revisiones encontramos errores que no
se veían a simple vista, por ejemplo que al eliminar un amigo no se borraba su conversación, o que se podía
meter a un grupo a alguien que no era amigo. También resolvimos conflictos entre ramas que cambiaban los
mismos archivos.

Lo que más se me complicó fue preparar mi laptop como servidor: instalar Java, NetBeans y MySQL, entender
por qué un módulo de Maven no encontraba a otro y lograr que otra computadora se conectara por la red con
la IP correcta y el firewall. El momento en que mandamos el primer mensaje entre dos laptops distintas fue
cuando vi que el sistema realmente funcionaba.

Me quedo con que en un proyecto de equipo no basta con que cada quien haga su parte: hay que coordinarse,
revisar el trabajo de los demás y probar todo junto antes de entregar.
