# Conclusión

**Integrante 10 — Chat de Grupos** · XDAura67

Mi parte del proyecto fue el Chat de Grupos: que los miembros de un grupo puedan mandarse mensajes y que
cualquiera que entre después pueda leer todo lo que se escribió antes. También me tocó explicar en el manual
cómo se usa la ventana de Grupos, cómo se elimina una cuenta y cómo funciona la ventana del servidor.

Lo que más aprendí fue cómo funciona el modelo cliente-servidor en la práctica. Al principio pensaba que los
mensajes iban directo de una computadora a otra, pero en realidad todo pasa por el servidor: él revisa quién
manda el mensaje, lo guarda en la base de datos y luego lo reparte a los que están conectados. También entendí
por qué los mensajes del grupo se guardan en MySQL y no solo en memoria, porque así no se pierden aunque alguien
esté desconectado, y quien se une tarde puede ver toda la conversación.

Lo que más se me complicó fue entender las reglas de los grupos, sobre todo la del mínimo de 3 integrantes y que
las invitaciones pendientes también cuentan. También me costó un poco seguir el camino completo de un mensaje,
desde la ventana del cliente hasta la base de datos y de regreso, pero hacer el diagrama de secuencia me ayudó
mucho a verlo claro.

En general, el proyecto me sirvió para ver cómo se juntan varias cosas que habíamos visto por separado
(interfaces gráficas, sockets, hilos y bases de datos) en un solo sistema, y lo importante que es trabajar en
equipo, porque cada parte dependía de lo que hacían los demás.
