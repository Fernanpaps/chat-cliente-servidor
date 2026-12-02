# Instalación del chat en Windows

Prepare primero la computadora que actuará como servidor. Después repita la configuración del cliente en cada laptop participante.

## Computadora servidor

1. Instale Java según los requisitos y MySQL Server 8.4. Inicie el servicio de MySQL. En MySQL Workbench abra una conexión local, seleccione **File → Open SQL Script**, abra **bd/esquema.sql** y ejecute el script completo. Actualice la lista de esquemas y compruebe que aparece la base **chat**.

   [CAPTURA: esquema chat con sus tablas en MySQL Workbench]
2. Coloque **chat-servidor.jar** y **servidor.properties** en una carpeta. Abra el archivo de propiedades en Bloc de notas. Compruebe que contiene las siguientes claves y sustituya los datos de ejemplo por las credenciales locales. Guarde el archivo.

   ```properties
   servidor.puerto=5000
   bd.url=jdbc:mysql://localhost:3306/chat
   bd.usuario=root
   bd.contrasena=CONTRASENA_LOCAL
   ```
3. Permita la conexión entrante al puerto TCP 5000 para la red local del equipo en el firewall del servidor. Abra CMD desde la carpeta del JAR y ejecute `java -jar chat-servidor.jar`. Mantenga el programa abierto y comunique a los participantes la IPv4 que muestra su ventana.

   [CAPTURA: ventana del servidor con su dirección IPv4 y puerto]

## Cada computadora cliente

1. Conéctese a la misma red wifi que el servidor. Descargue el ZIP del cliente. Si Windows marca el ZIP del equipo como bloqueado, abra **Propiedades**, marque **Desbloquear** si aparece y pulse **Aplicar**. Seleccione **Extraer todo**.
2. Abra la carpeta extraída. Deben quedar juntos **chat-cliente.jar**, **cliente.properties** y **Abrir chat.bat**.

   [CAPTURA: los tres archivos en la carpeta extraída]
3. Abra **cliente.properties** con Bloc de notas y escriba la IP que aparece en la computadora del servidor. Por ejemplo, si muestra 192.168.1.199, la configuración queda así:

   ```properties
   servidor.host=192.168.1.199
   servidor.puerto=5000
   ```

   Guarde con **Ctrl + S**. Si cambian de red, compruebe de nuevo la IP.

   [CAPTURA: cliente.properties con la IP de la prueba]
4. Haga doble clic en **Abrir chat.bat**. También puede abrir CMD en esa carpeta y ejecutar `java -jar chat-cliente.jar`. Inicie sesión y pida a otro participante que entre con su propia cuenta. En **Usuarios**, seleccione al compañero conectado y pulse **Enviar mensaje**. Confirmen la recepción y la respuesta.

   [CAPTURA: cliente conectado y mensaje recibido en la otra laptop]
5. Si no conecta, verifique que el servidor sigue abierto y que ambos equipos usan la misma red, IP de destino y puerto. En PowerShell ejecute `Test-NetConnection 192.168.1.199 -Port 5000`, sustituyendo la IP por la actual. **TcpTestSucceeded: True** indica que el puerto responde. Si devuelve **False**, revise la IP, el firewall del servidor y si la red permite comunicación entre dispositivos.
