# Casos de uso y pruebas de StageLink

La aplicación se verificó con una base de datos aislada y datos ficticios. Los recorridos se ejecutaron en un navegador contra Tomcat, Apache/PHP y MySQL en funcionamiento. No se utilizaron cuentas ni compras de producción.

## CU1. Registrar usuario

**Actor:** visitante que desea una cuenta de artista o productora.

**Precondiciones:** aplicación disponible y formulario de creación de cuenta abierto.

**Flujo principal:**

1. El visitante escribe nombre, tipo de cuenta, correo y contraseña.
2. Confirma la contraseña y pulsa Crear cuenta.
3. La aplicación valida el formulario y solicita el registro a PHP.
4. PHP guarda el usuario y el hash de contraseña en MySQL.
5. El visitante inicia sesión y accede con los permisos de su cuenta.

**Postcondición:** existe una cuenta y la sesión permite acceder a las funciones del rol elegido.

| Prueba | Datos o acción | Resultado esperado | Resultado observado |
| --- | --- | --- | --- |
| CU1-P1: registro correcto | Artista Uno, actor@example.test, rol artista y contraseña válida | Una cuenta registrada; inicio de sesión correcto | Una fila en usuario, hash PBKDF2 y acceso como actor |
| CU1-P2: registro de productora | Productora de Prueba, productora@example.test | Cuenta con permisos de productora | Acceso a gestión de convocatorias y obras |
| CU1-P3: correo duplicado | Repetir el correo actor@example.test | Mensaje de correo registrado; sin segunda cuenta | Se mostró el mensaje y se conservó una única fila |
| CU1-P4: permiso de rol | Un actor solicita gestionar obras | Acceso denegado | Respuesta HTTP 403 |

**Comprobación del uso de PHP:** el registro de acceso de Apache confirmó solicitudes POST a registro.php y login.php durante estos recorridos.

## CU2. Postularse a una convocatoria

**Actor principal:** artista con sesión iniciada.

**Actor relacionado:** productora propietaria de la convocatoria.

**Precondiciones:** productora con suscripción de prueba activa y una convocatoria publicada que contiene un rol disponible.

**Flujo principal:**

1. La productora crea y publica la convocatoria con su rol.
2. El artista abre el detalle y pulsa la opción de postularse.
3. Completa la nota y envía la postulación.
4. La aplicación guarda la solicitud.
5. El artista consulta su postulación y la productora ve al candidato en su panel.

**Postcondición:** la postulación aparece en ambas cuentas y conserva su relación con el rol y la convocatoria.

| Prueba | Datos o acción | Resultado esperado | Resultado observado |
| --- | --- | --- | --- |
| CU2-P1: postulación correcta | Convocatoria prueba PHP, Personaje Principal, Artista Uno | Una solicitud visible al artista y a la productora | Una fila en postulacion y presencia en ambos paneles |
| CU2-P2: reenvío | Volver a enviar la misma postulación al mismo rol | Sin segunda postulación | Se conservó una única fila |

Para aislar la prueba de este caso, la convocatoria no exigió materiales adicionales. El perfil y los materiales siguen perteneciendo a la misma cuenta registrada mediante PHP.

## CU3. Comprar entradas como invitado

**Actor principal:** visitante invitado.

**Actor relacionado:** productora que publica la obra y su función.

**Precondiciones:** función publicada, cierre de ventas futuro y lugares disponibles.

**Flujo principal:**

1. La productora crea la obra, fecha, recinto, zona, precio y aforo.
2. El invitado consulta la cartelera y selecciona las entradas.
3. Escribe nombre y correo y confirma el pago de prueba.
4. La aplicación valida la disponibilidad y ejecuta la transacción.
5. Al aprobarse el pago, entrega el comprobante y las entradas en PDF.
6. La productora consulta la venta y puede validar cada entrada.

**Postcondición de éxito:** compra, pago, entradas y aforo se confirman juntos.

**Postcondición de fallo:** no se confirma una nueva compra, no se emiten entradas y no se ocupan lugares.

| Prueba | Datos o acción | Resultado esperado | Resultado observado |
| --- | --- | --- | --- |
| CU3-P1: pago rechazado | Dos entradas de B/. 10.00; opción de prueba rechazada | Mensaje de rechazo y reversión completa | HTTP 402; cero compras, pagos, entradas y lugares ocupados nuevos |
| CU3-P2: pago aprobado | Reintentar las dos entradas con pago aprobado | Compra por B/. 20.00 y dos entradas | Una compra, un pago, dos entradas y dos lugares ocupados; PDF de dos páginas |
| CU3-P3: venta visible | Abrir ventas de la productora | Mostrar la compra del invitado | La compradora y su compra aparecieron en ventas |
| CU3-P4: último lugar concurrente | Doce compradores intentan adquirir el lugar restante | Una compra confirmada; once rechazos por aforo | Una respuesta 201 y once respuestas 409; tres lugares vendidos de tres |
| CU3-P5: recuperación | Código de compra y correo correctos | Recuperar el comprobante y el PDF | PDF de dos páginas recuperado |
| CU3-P6: acceso único | Validar dos veces el mismo código de entrada | Registrar un solo ingreso | Primer acceso aceptado y segundo uso rechazado |

## Transacción de la base de datos

El método Ticketing.purchase, en src/main/java/stagelink/Ticketing.java, agrupa el registro de la compra, el pago, la emisión de entradas y la actualización del aforo.

Utiliza setAutoCommit(false), bloqueo de la función y sus zonas con SELECT FOR UPDATE, commit al confirmar y rollback cuando se rechaza el pago o aparece un error. La opción de pago rechazado se evalúa después de efectuar escrituras dentro de la transacción, lo que demuestra una reversión real.

La integración de PHP cubre el registro y la comprobación de credenciales. La transacción de compra de entradas se conserva en Java/MySQL.

## Verificaciones adicionales

- Compatibilidad de hashes Java/PHP en ambos sentidos, con acentos y emoji.
- Acceso a una cuenta anterior con hash Java.
- Actualización del formato de una contraseña antigua al iniciar sesión.
- Protección CSRF de los formularios.
- Rechazo de solicitudes al servicio PHP sin su token interno.
- Bloqueo del acceso a los archivos PHP a través del puerto público de Tomcat.
- Comprobación del arranque y supervisión conjunta de los procesos.
- Recorridos de interfaz sin errores de JavaScript.

## Entorno y alcance

Se compiló el WAR con compatibilidad Java 17 y se ejecutaron las pruebas con Java 21, Tomcat 9, PHP 8.4, Apache 2.4, MySQL 8.4 y Chromium.

Se validaron la sintaxis PHP, el arranque conjunto y la configuración Apache empleada por el despliegue. La construcción de la imagen Docker completa y la comprobación del sitio público corresponden al despliegue posterior en Railway.

El pago es simulado. Las entradas se entregan en pantalla y PDF; el correo se utiliza para recuperar la compra.
