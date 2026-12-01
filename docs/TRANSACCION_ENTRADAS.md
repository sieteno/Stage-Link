# StageLink: compra de entradas y transacción

Las productoras crean las obras y sus funciones. El público compra como invitado, sin crear una cuenta. El pago es una simulación académica: no solicita datos de tarjeta y no mueve dinero real.

## Recorrido de la aplicación

1. La productora inicia sesión y abre **Mis obras y entradas**.
2. En **Crear obra y función**, escribe la información de la obra, fecha, teatro, dirección y cierre de ventas. Agrega de una a diez zonas con su aforo y precio.
3. Una función publicada aparece en la **Cartelera**. Puede guardarse como borrador y publicarse posteriormente.
4. El visitante entra mediante **Entrar como invitado**, elige una función y selecciona de una a diez entradas.
5. Escribe nombre y correo. Selecciona pago de prueba aprobado o rechazado.
6. Al aprobarse, recibe el comprobante y las entradas con códigos individuales y QR. Puede descargar el PDF y recuperarlo en **Mis entradas** con su código de compra y correo.
7. La productora consulta **Ver ventas** y registra cada ingreso en **Control de acceso**. El mismo código no permite dos ingresos.

El correo se utiliza para recuperar la compra. Esta versión entrega las entradas en pantalla y PDF; no envía correos electrónicos. Cada zona tiene acceso general, sin selección de butacas individuales.

## Dónde está la transacción

El método **Ticketing.purchase** está en **src/main/java/stagelink/Ticketing.java**. La confirmación se solicita desde **purchase-tickets.jsp**.

La conexión desactiva la confirmación automática con **conn.setAutoCommit(false)**. Desde ese momento, las siguientes operaciones forman una única transacción:

| Paso | Tabla | Operación |
| --- | --- | --- |
| Bloquear la función y sus zonas | funcion_teatro, zona_funcion | Lectura con SELECT ... FOR UPDATE |
| Comprobar la solicitud | compra_entrada | Detectar si esa misma compra ya fue confirmada |
| Validar venta y disponibilidad | funcion_teatro, zona_funcion | Verificar cierre, versión, precios y lugares |
| Registrar la compra | compra_entrada | Guardar comprador, cantidad, importe y datos de la función |
| Ocupar los lugares | zona_funcion | Incrementar vendidas, sin superar capacidad |
| Emitir entradas | entrada_obra | Crear un código individual por entrada |
| Registrar el pago simulado | pago_entrada | Guardar referencia, importe y resultado de prueba |

Si todo termina correctamente, **conn.commit()** confirma los cambios juntos. Un pago rechazado o una excepción provoca **conn.rollback()**: se deshacen la compra, el pago, las entradas y la ocupación del aforo. Finalmente se restablece la confirmación automática.

La opción **Tarjeta de prueba rechazada** se evalúa después de escribir los registros dentro de la transacción. Por ello permite demostrar una reversión real de MySQL. No se limita a mostrar un mensaje antes de intentar guardar.

Las tablas nuevas utilizan InnoDB. La productora y las compras bloquean primero la misma función; la edición no puede cambiar el aforo durante una compra en curso. Las cantidades y precios se validan en el servidor. Una clave única de solicitud evita duplicar una compra al reenviar el formulario.

Las notificaciones se generan después de confirmar la compra. Un fallo al notificar no deshace una compra ya confirmada.

## Demostración para la profesora

### Pago aprobado

1. Crear una función publicada con una zona de aforo 3 y precio B/. 10.00.
2. Como invitado, seleccionar 2 entradas y pagar con la opción aprobada.
3. Mostrar el comprobante por B/. 20.00 y el PDF de dos entradas.
4. Como productora, abrir **Ver ventas** y comprobar las 2 entradas emitidas y el lugar restante.

Resultado: se guardan una compra, un pago y dos entradas; el aforo ocupado aumenta en dos.

### Pago rechazado

1. Anotar el aforo disponible y las compras actuales.
2. Preparar otra compra y seleccionar la opción rechazada.
3. Mostrar el error y revisar la disponibilidad y las ventas de la productora.

Resultado: no aparece una nueva compra ni un pago; no se emiten entradas y el aforo disponible conserva su valor anterior.

### Último lugar

1. Crear una función con un único lugar.
2. Abrir dos ventanas independientes, por ejemplo una normal y otra de incógnito.
3. En ambas, preparar la compra antes de pagar.
4. Confirmar en las dos ventanas.

Resultado: una compra se confirma; la otra informa que ya no hay lugares. El aforo nunca se vuelve negativo.

### Acceso único

1. Copiar el código ENT-... de una entrada emitida.
2. Validarlo desde la productora que creó esa función.
3. Intentar validarlo por segunda vez.

Resultado: se registra un ingreso y se rechaza el segundo uso. El QR contiene ese mismo código, que puede introducirse con un lector que devuelva texto.

## Consultas de comprobación

Cambiar 1 por el identificador de la función que se está probando. Son consultas de lectura.

```sql
SET @funcion_prueba = 1;

SELECT nombre, capacidad, vendidas, capacidad - vendidas AS disponibles
FROM zona_funcion
WHERE funcion_id = @funcion_prueba;

SELECT c.codigo, c.comprador_nombre, c.cantidad,
       c.total_centavos / 100.00 AS total_prueba,
       p.referencia, p.resultado, p.modo_prueba
FROM compra_entrada c
JOIN pago_entrada p ON p.compra_id = c.id
WHERE c.funcion_id = @funcion_prueba;

SELECT e.codigo, e.zona_nombre, e.numero, e.estado
FROM entrada_obra e
JOIN compra_entrada c ON c.id = e.compra_id
WHERE c.funcion_id = @funcion_prueba;

SELECT COUNT(*) AS zonas_sobrevendidas
FROM zona_funcion
WHERE vendidas > capacidad;
```

## Verificación realizada

Pruebas efectuadas en un entorno local separado, con MySQL 8.4, Tomcat 9, Java 21 y Chromium. No se han realizado compras ni cambios en la base de producción.

| Prueba | Resultado observado |
| --- | --- |
| Actualizar una base existente | Se crearon cinco tablas InnoDB y se conservó una convocatoria previa |
| Productora crea obra y dos zonas desde la interfaz | Función visible en cartelera; borrador oculto al público |
| Invitado compra sin registro | Compra por B/. 25.50, dos entradas, sin crear un usuario |
| Pago rechazado tras escribir los registros | Cero compras, pagos, entradas y lugares ocupados nuevos |
| Reenviar la misma compra | Mismo comprobante, sin duplicados |
| Dos confirmaciones simultáneas de la misma solicitud | Una compra y un solo pago |
| Veinte compradores simultáneos de un lugar | Una compra aprobada y diecinueve rechazadas por aforo |
| Fallo SQL forzado al registrar el pago | Reversión completa; reintento posterior correcto |
| Compra de varias zonas cuando una se agota | Sin emisión ni ocupación parcial de las otras zonas |
| Recuperación de entradas | Código y correo correctos permiten recuperar; correo incorrecto no permite acceso |
| PDF y QR | Dos páginas con datos correctos; QR decodificado desde el PDF |
| Validar una entrada dos veces, también simultáneamente | Un solo ingreso permitido |
| Otra productora o visitante consulta datos privados | Acceso denegado |
| Editar función y cerrar/reabrir ventas | Operaciones verificadas; selección anterior invalidada al cambiar precios |
| Pantallas de 390 píxeles | Cartelera y compra sin desbordamiento horizontal |

## Alcance de la entrega

- El pago es de prueba. No se ha conectado una pasarela real.
- Las entradas se entregan en pantalla y PDF, con recuperación por código y correo.
- Las fechas y horas de las funciones se interpretan en la zona de Panamá.
- El aforo se controla por zona; las entradas numeradas no representan butacas asignadas.
- Cada productora administra sus propias funciones, ventas y accesos.
- Una función con entradas emitidas conserva título, teatro, dirección y fecha. Se pueden ajustar la descripción, cierre de ventas, capacidad y precios futuros. La capacidad no puede ser menor que las entradas ya emitidas.
