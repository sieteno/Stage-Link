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

**Precondiciones:** productora con suscripción de prueba activa y una convocatoria publicada que contiene un rol disponible. Las opciones de interpretación declaradas por el artista deben incluir el género del personaje cuando el rol lo restringe. El perfil también debe acreditar los idiomas y las habilidades configurados como obligatorios para ese rol.

**Flujo principal:**

1. La productora crea y publica la convocatoria con su rol.
2. El artista abre el detalle y pulsa la opción de postularse.
3. Completa la nota y envía la postulación.
4. La aplicación comprueba otra vez la fecha límite y los requisitos del perfil, y guarda la solicitud si se cumplen.
5. El artista consulta su postulación y la productora ve al candidato en su panel.

**Postcondición:** la postulación aparece en ambas cuentas y conserva su relación con el rol y la convocatoria.

**FA-01. El perfil no acredita los requisitos obligatorios del rol**

1. El artista selecciona un rol o intenta enviar su postulación.
2. El sistema compara el género del personaje con las opciones de interpretación declaradas por el artista, además de los idiomas y las habilidades obligatorios, usando los datos actuales de su perfil.
3. Si falta alguno, informa cuáles no se acreditan y ofrece revisar el perfil. No habilita la postulación a ese rol.
4. Un envío directo o un formulario antiguo también se rechaza en el servidor antes de guardar.

**Postcondición de FA-01:** no se registra una nueva postulación ni se generan notificaciones de éxito.

**FA-02. La fecha límite de postulación ha vencido**

1. El artista intenta abrir o enviar la postulación.
2. El sistema consulta la fecha límite de la convocatoria y la compara con la fecha actual de Panamá.
3. Si el plazo terminó, muestra «El plazo para postularse a esta convocatoria terminó» y rechaza el envío.
4. La validación se repite en el servidor aunque el formulario se hubiera abierto antes del vencimiento.

**Postcondición de FA-02:** no se registra una nueva postulación ni se generan notificaciones de éxito.

La fecha límite de hoy sigue siendo válida durante ese día en Panamá. La fecha de la audición es un dato distinto. Una convocatoria cerrada muestra un mensaje propio aunque su fecha límite sea futura.

El campo **Géneros de personaje que puedes interpretar** describe las opciones de interpretación artística, no la identidad personal. Admite Femenino, Masculino y No binario, con una o varias selecciones. Si el perfil solo declara Masculino, no se permite una postulación a un personaje Femenino. Un rol con **Cualquier género**, o sin género configurado, no aplica esta restricción. Sin opciones seleccionadas, el artista solo puede postularse a roles sin restricción de género. Las selecciones únicas de los perfiles anteriores se conservan. La comparación se repite en el servidor antes de guardar, aunque se modifique el formulario o el perfil cambie después de abrirlo.

Los demás requisitos obligatorios se configuran al crear o editar cada rol, en las listas **Idiomas obligatorios** y **Habilidades obligatorias**, separadas por comas. Se deben acreditar todos los elementos de ambas listas, además de cumplir la compatibilidad de interpretación. La comparación reconoce términos completos e ignora mayúsculas, tildes y espacios repetidos; no interpreta sinónimos ni condiciones escritas en texto libre. Las listas vacías no restringen idiomas ni habilidades. Los requisitos se conservan en roles_json y las opciones de interpretación en el campo gender de perfil_actor_json; no se requiere cambiar el esquema de MySQL.

| Prueba | Datos o acción | Resultado esperado | Resultado observado |
| --- | --- | --- | --- |
| CU2-P1: postulación correcta | Convocatoria prueba PHP, Personaje Principal, Artista Uno | Una solicitud visible al artista y a la productora | Una fila en postulacion y presencia en ambos paneles |
| CU2-P2: reenvío | Volver a enviar la misma postulación al mismo rol | Sin segunda postulación | Se conservó una única fila |
| CU2-P3: perfil incompatible | Rol con español e inglés y canto; perfil con español y danza | Bloquear e indicar inglés y canto como faltantes | Botón deshabilitado; envío directo rechazado; sin postulaciones ni notificaciones nuevas |
| CU2-P4: perfil compatible | Perfil con espanol; INGLES y danza, canto | Permitir la postulación ignorando diferencias de mayúsculas y tildes | Postulación confirmada y candidato visible para la productora |
| CU2-P5: plazo vencido | Abrir el formulario y vencer después su fecha límite | Rechazar el formulario antiguo y cualquier envío directo | Mensaje de plazo terminado; sin postulaciones ni notificaciones nuevas |
| CU2-P6: fecha límite de hoy | Enviar durante la fecha límite en Panamá | Permitir la postulación | Postulación confirmada |
| CU2-P7: convocatoria cerrada | Cerrar una convocatoria con plazo futuro | Rechazar sin confundir cierre con vencimiento | Mensaje propio de convocatoria cerrada; reapertura posterior correcta |
| CU2-P8: requisitos modificados | Abrir un formulario compatible y agregar después acrobacia como obligatoria | Volver a comprobar los requisitos actuales | Formulario antiguo rechazado por faltar acrobacia; sin registros nuevos |
| CU2-P9: rol sin restricciones | Artista sin opciones de interpretación y rol con Cualquier género y listas obligatorias vacías | Conservar la posibilidad de postularse | Postulación confirmada |
| CU2-P10: interpretación incompatible | Perfil con solo Masculino; personaje Femenino | Bloquear y explicar la incompatibilidad | Rol excluido del formulario; envío manipulado rechazado sin postulación ni notificaciones nuevas |
| CU2-P11: varias interpretaciones | Seleccionar Femenino y Masculino, guardar y recargar | Conservar ambas opciones y permitir los roles correspondientes | Ambas casillas conservadas; postulación al personaje Femenino confirmada |
| CU2-P12: borrar interpretación | Desmarcar todas las opciones y guardar | Borrar la selección anterior y restringir los roles que exigen una opción | Selección vacía persistida; aviso para completar el perfil; Cualquier género siguió disponible |
| CU2-P13: perfil modificado | Abrir una postulación Masculino y cambiar el perfil a solo Femenino en otra página | Comprobar el perfil actual al enviar | Formulario antiguo rechazado sin postulación ni notificaciones nuevas |
| CU2-P14: interpretación No binario | Perfil con solo No binario | Permitir ese personaje y restringir los demás | Postulación No binario confirmada; personaje Masculino bloqueado |
| CU2-P15: personaje modificado | Productora cambia un personaje Femenino a Masculino; perfil Masculino | Aplicar el requisito actual del rol | Edición guardada y postulación confirmada |
| CU2-P16: perfil anterior | Perfil JSON anterior con una única selección Masculino | Conservar la selección y el resto del perfil | Casilla Masculino marcada; fecha de nacimiento y habilidades conservadas |

Para aislar la prueba de este caso, la convocatoria no exigió materiales adicionales. El perfil y los materiales siguen perteneciendo a la misma cuenta registrada mediante PHP.

Las comprobaciones de requisitos, interpretación y fechas se ejecutaron con datos ficticios en una base MySQL 8.4 aislada, Tomcat 9 y Chromium. En esta ejecución local se utilizó la alternativa Java de registro e ingreso, sin modificar la integración PHP del despliegue. Pasaron 24 pruebas unitarias y 14 comprobaciones de interfaz y persistencia de la corrección de compatibilidad. Se comprobó el guardado de varias interpretaciones, la compatibilidad de perfiles anteriores, el rechazo de envíos manipulados y formularios antiguos, la edición del personaje, la combinación con idiomas y habilidades, el plazo vencido y la fecha límite de hoy. El perfil y el detalle se presentaron a 390 píxeles sin desbordamiento ni errores JavaScript. Las pruebas unitarias están en src/test/java/stagelink/ApplicationRequirementsTest.java y se ejecutan con mvn test, utilizando un JDK compatible con Java 17 o posterior. La publicación en Railway requiere desplegar estos cambios.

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
