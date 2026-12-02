# Requisitos mínimos

| Recurso | Computadora cliente | Computadora servidor |
|---|---|---|
| Sistema y memoria | Windows 10 u 11 y 4 GB de RAM | Windows 10 u 11 y 4 GB de RAM |
| Java | Java 17 o posterior. El equipo recomienda JDK 24. | Java 17 o posterior. El equipo recomienda JDK 24. |
| Red | Misma red local que el servidor, con comunicación entre equipos. | Dirección IPv4 accesible por los clientes y conexiones entrantes permitidas por TCP al puerto 5000 en la red del equipo. |
| Archivos | chat-cliente.jar, cliente.properties y Abrir chat.bat | chat-servidor.jar, servidor.properties y bd/esquema.sql |
| Base de datos | El cliente consulta los datos a través del servidor. | MySQL Server 8.4 en ejecución, con la base chat creada mediante el script del proyecto. |

Para verificar Java, abra CMD y ejecute `java -version`. Los archivos JAR permiten ejecutar el sistema sin instalar NetBeans.
