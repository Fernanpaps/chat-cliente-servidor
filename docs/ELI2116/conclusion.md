# Conclusión — ELI2116

**Integrante 3 — Base de datos y registro del servidor**

En este proyecto me tocó la parte que guarda la información del sistema: la base de datos en MySQL, las
clases que la usan (`BaseDatos` y los DAO) y la bitácora donde el servidor registra todo lo que pasa. En la
documentación me tocó además el caso de uso de registrar una cuenta nueva, el diagrama de la base de datos y
el diagrama de clases.

Lo primero que entendí fue la diferencia entre lo que se guarda y lo que no. Las cuentas, las amistades, las
invitaciones y los mensajes de amigos y de grupos tienen que seguir ahí aunque se reinicie el servidor, por eso
van en tablas. En cambio, el Chat de Usuarios es temporal y se borra cuando alguien cierra sesión, así que no
tiene tabla y vive en la memoria del servidor. Diseñar el esquema me obligó a pensar en las reglas del proyecto:
que el nombre de usuario sea la llave primaria para que no haya cuentas repetidas, que una amistad se guarde una
sola vez, y que al eliminar una cuenta o un grupo se borre todo lo relacionado en cascada, con la excepción del
dueño de un grupo, que se cambia antes para que el grupo no desaparezca.

También aprendí por qué conviene separar el acceso a la base en clases DAO: los demás módulos no escriben SQL,
solo llaman a métodos como `UsuarioDAO.crear()`, y todo usa `PreparedStatement` para que lo que escribe un
usuario nunca se mezcle con la consulta. En el registro de una cuenta vi lo importante que es no guardar la
contraseña tal cual: se guarda un hash con sal, así que ni viendo la base se puede saber la contraseña de
alguien. Y con la bitácora entendí que en un sistema donde muchos clientes hacen cosas al mismo tiempo, tener un
registro de cada evento es la única forma de saber qué pasó cuando algo falla.

Lo que más se me complicó fue la parte práctica de MySQL: instalarlo, entender que la base no viene dentro del
proyecto sino que hay que crearla en cada computadora que funciona como servidor, y ejecutar el script desde la
consola, donde un detalle como poner la ruta entre comillas hacía la diferencia. Después, hacer los diagramas
me ayudó a ver el sistema completo y cómo cada tabla y cada clase se conectan con las partes de mis compañeros.

Me quedo con que la base de datos es la memoria del sistema: si está bien diseñada, las demás partes pueden
confiar en que la información se guarda completa y consistente, y si está mal, el error aparece en todas.
