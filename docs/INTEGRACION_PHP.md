# Integración de PHP en StageLink

El registro y la comprobación de credenciales se realizan en PHP durante la ejecución mediante Docker. La interfaz JSP conserva las pestañas de acceso, la sesión y la navegación de actores y productoras. Los módulos de convocatorias, perfiles, postulaciones y entradas utilizan la misma base MySQL.

## Archivos y responsabilidades

| Archivo | Responsabilidad |
| --- | --- |
| php/registro.php | Validar y registrar cuentas en la tabla usuario |
| php/login.php | Comprobar credenciales y actualizar contraseñas antiguas al formato actual |
| php/passwords.php | Generar y comprobar hashes compatibles con Java |
| php/perfil.php | Obtener los datos básicos de una cuenta y construir el perfil de acceso |
| php/conexion.php | Conectar a MySQL con las variables del entorno |
| php/api.php | Validar el acceso interno y responder en JSON |
| php/health.php | Comprobar el servicio y la extensión pdo_mysql |
| Authentication.java | Conectar los formularios JSP con PHP y devolver el usuario autenticado |
| auth.jsp | Mantener la sesión, la protección CSRF y los mensajes de acceso |
| deploy/start.sh | Iniciar y supervisar PHP/Apache y Tomcat |
| Dockerfile | Construir y empaquetar ambos componentes |

## Flujo de registro y acceso

El navegador envía el formulario a auth.jsp. SessionFilter valida el token CSRF. Authentication solicita a PHP el registro o la comprobación de credenciales. PHP consulta MySQL mediante sentencias preparadas. Al ingresar correctamente, Java cambia el identificador de sesión, guarda el usuario y su rol y dirige al visitante al feed.

La cookie de sesión continúa siendo JSESSIONID. PHP funciona como servicio interno y no crea una segunda sesión de usuario. Así, la cuenta autenticada puede usar perfiles, convocatorias y postulaciones dentro de la aplicación existente.

Apache/PHP escucha en 127.0.0.1:9001 dentro del contenedor. Tomcat atiende el sitio público en PORT, con valor predeterminado 8080. El servicio PHP exige además un token interno que se genera al arrancar y se comparte con Java dentro de ese contenedor.

## Compatibilidad con la base existente

La implementación utiliza las columnas reales de usuario: id, nombre, rol, correo, hash_contrasena, perfil_actor_json y perfil_productora_json. Los roles son actor y producer.

Las consultas del ZIP original usaban id_usuario, apellido, activo y otras columnas que no pertenecen a este esquema. La integración conserva la estructura de base ya utilizada por la aplicación.

## Contraseñas

El formato sigue siendo PBKDF2-HMAC-SHA256, con 600000 iteraciones, salt aleatorio de 16 bytes y resultado de 32 bytes, codificados en Base64 URL sin relleno.

Se comprobó que PHP puede verificar hashes producidos por Java y que Java verifica los producidos por PHP, incluidos caracteres acentuados y emoji. Las contraseñas antiguas compatibles se actualizan después de un acceso correcto.

El código passwords.php implementa esas operaciones. No contiene ni genera la contraseña del servicio MySQL.

## Variables de conexión

Se mantienen MYSQLHOST, MYSQLPORT, MYSQLDATABASE, MYSQLUSER y MYSQLPASSWORD. PHP también acepta los alias DB_HOST, DB_PORT, DB_NAME, DB_USER y DB_PASS cuando no existe la variable MYSQL correspondiente.

Si existe JDBC_URL, se utiliza su host, puerto y nombre de base para mantener la misma conexión que Java. El usuario y la contraseña siguen obteniéndose de las variables respectivas.

No es necesario crear otro servicio ni cambiar la base de datos para activar esta integración en Railway. El arranque incluido prepara PHP_AUTH_URL y genera PHP_AUTH_TOKEN automáticamente.

## Ejecución local en Eclipse

La entrega incluye la corrección de Eclipse a Java 17 y Maven. Si no se define PHP_AUTH_URL, la aplicación mantiene el acceso Java para el trabajo local de quienes usan únicamente Eclipse y Tomcat.

Para comprobar PHP localmente se debe ejecutar el despliegue completo mediante Docker, o configurar un Apache/PHP interno con pdo_mysql y definir PHP_AUTH_URL y el mismo PHP_AUTH_TOKEN en ambos procesos. El token debe tener al menos 32 caracteres.

Una configuración que usa solamente Java localmente no demuestra la ejecución de PHP. En el despliegue completo, PHP se inicia y se comprueba antes de arrancar Tomcat. Si falla alguno de los procesos, el arranque termina y permite al entorno de despliegue reiniciar el servicio.

## Fuentes técnicas

- https://www.php.net/manual/en/function.hash-pbkdf2.php
- https://hub.docker.com/_/php
- https://docs.railway.com/builds/dockerfiles
