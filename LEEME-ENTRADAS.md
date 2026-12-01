# StageLink: actualización de entradas

Este ZIP contiene únicamente archivos nuevos o modificados sobre la versión de main identificada por 9493d05. Conserva los cambios anteriores del proyecto, incluidas las pestañas de iniciar sesión y crear cuenta.

## Instalar usando solo la web de GitHub

1. Descomprime el ZIP.
2. Abre el repositorio sieteno/Stage-Link y selecciona la rama main.
3. En la raíz del repositorio, elige Add file → Upload files.
4. Arrastra el archivo pom.xml y la carpeta src extraídos. Conserva la estructura de carpetas. Puedes incluir también docs, que contiene la guía de sustentación.
5. Comprueba que las rutas comiencen por pom.xml o src/main/…, sin una carpeta adicional delante, y confirma con Commit changes.
6. Espera a que Railway termine de desplegar ese commit. Si no inicia el despliegue automáticamente, abre el servicio Stage-Link en Railway y despliega el último commit.

No subas el ZIP como archivo al repositorio. No necesitas borrar el repositorio ni las carpetas existentes.

El pom.xml actualizado incluye las dependencias para generar PDF y QR. Debe subirse junto con src en el mismo commit.

## Primer recorrido

1. En el sitio de Railway, inicia sesión como productora.
2. Abre Mis obras y entradas → Crear obra y función.
3. Completa la información, indica fechas futuras y agrega zonas con aforo y precio.
4. Guarda la función como publicada.
5. Abre una ventana de incógnito y entra al inicio del sitio.
6. Pulsa Entrar como invitado, selecciona la función y compra entradas con nombre y correo.
7. Usa Tarjeta de prueba aprobada para confirmar o Tarjeta de prueba rechazada para demostrar la reversión.
8. Descarga el PDF y guarda el código de compra.
9. Como productora, abre Ver ventas y Control de acceso.

La cartelera está en shows.jsp; la gestión de productoras, en my-shows.jsp. Son rutas dentro del mismo dominio de Railway.

## Base de datos

Se mantiene el MySQL existente y sus variables de conexión. Al abrir el módulo por primera vez, la aplicación crea cinco tablas adicionales: funcion_teatro, zona_funcion, compra_entrada, pago_entrada y entrada_obra. No es necesario ejecutar una importación manual ni cambiar las credenciales.

## Qué incluye

- Obras y funciones creadas por productoras, con borrador, publicación y apertura/cierre de ventas.
- Precio y aforo por zona.
- Compra como invitado sin crear cuenta.
- Pago simulado aprobado y rechazado.
- Transacción real de MySQL para compra, pago, entradas y aforo.
- Protección contra compras duplicadas y sobreventa.
- Comprobantes y entradas en PDF con código individual y QR.
- Recuperación por código de compra y correo.
- Ventas por productora y registro de un único acceso por entrada.

El pago es de prueba y no cobra dinero real. Las entradas se entregan en pantalla y PDF. El correo sirve para recuperar la compra; no se envían mensajes automáticos.

## Sustentación

La guía docs/TRANSACCION_ENTRADAS.md explica el método Ticketing.purchase, commit, rollback, bloqueo del aforo y los casos de demostración.

La compilación y las pruebas se realizaron en un entorno local separado con MySQL, Tomcat y un navegador. Debes subir los archivos y desplegar para que estos cambios aparezcan en tu sitio de Railway.
