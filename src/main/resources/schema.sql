CREATE TABLE IF NOT EXISTS usuario (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(80) NOT NULL,
    rol VARCHAR(20) NOT NULL,
    correo VARCHAR(254) NOT NULL UNIQUE,
    hash_contrasena VARCHAR(255) NOT NULL,
    ciudad VARCHAR(120),
    biografia TEXT,
    telefono VARCHAR(40),
    perfil_actor_json MEDIUMTEXT,
    perfil_productora_json MEDIUMTEXT,
    suscripcion_json TEXT
) DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS audicion (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    productora_id INT,
    titulo VARCHAR(200) NOT NULL,
    tipo VARCHAR(80) NOT NULL,
    descripcion TEXT NOT NULL,
    tipo_compensacion VARCHAR(40),
    detalle_pago VARCHAR(255),
    requisitos TEXT,
    lugar VARCHAR(255),
    distrito VARCHAR(120),
    fecha_limite DATE,
    fecha_audicion DATE,
    hora TIME,
    publicada BOOLEAN NOT NULL DEFAULT TRUE,
    roles_json TEXT,
    materiales_json TEXT
) DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS postulacion (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    audicion_id INT NOT NULL,
    actor_id INT NOT NULL,
    rol_id VARCHAR(80) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nombre_rol VARCHAR(160) NOT NULL,
    nota TEXT,
    materiales_json TEXT,
    estado VARCHAR(20) NOT NULL DEFAULT 'pending',
    calificacion INT NOT NULL DEFAULT 0,
    nota_privada VARCHAR(500) NOT NULL DEFAULT '',
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY postulacion_unica (audicion_id, actor_id, rol_id),
    INDEX postulacion_actor (actor_id)
) DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS portafolio (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    usuario_id INT,
    tipo_material VARCHAR(50) NOT NULL,
    nombre VARCHAR(200) NOT NULL,
    etiquetas VARCHAR(255),
    enlace_externo VARCHAR(2048),
    archivo MEDIUMBLOB,
    nombre_archivo VARCHAR(200),
    mime_archivo VARCHAR(120),
    tamano_archivo INT NOT NULL DEFAULT 0,
    eliminado BOOLEAN NOT NULL DEFAULT FALSE
) DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS notificacion (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    usuario_id INT,
    mensaje TEXT NOT NULL,
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    leida BOOLEAN NOT NULL DEFAULT FALSE,
    enlace VARCHAR(255)
) DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS favorito (
    usuario_id INT NOT NULL,
    audicion_id INT NOT NULL,
    PRIMARY KEY (usuario_id, audicion_id)
) DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS funcion_teatro (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    productora_id INT NOT NULL,
    titulo VARCHAR(200) NOT NULL,
    descripcion TEXT NOT NULL,
    teatro VARCHAR(180) NOT NULL,
    direccion VARCHAR(255) NOT NULL,
    inicio DATETIME NOT NULL,
    cierre_ventas DATETIME NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'published',
    version INT NOT NULL DEFAULT 1,
    creada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX funciones_productora (productora_id),
    CHECK (estado IN ('draft','published','closed')),
    CHECK (cierre_ventas <= inicio)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS zona_funcion (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    funcion_id INT NOT NULL,
    nombre VARCHAR(80) NOT NULL,
    capacidad INT NOT NULL,
    vendidas INT NOT NULL DEFAULT 0,
    precio_centavos INT NOT NULL,
    UNIQUE KEY zona_nombre_unico (funcion_id,nombre),
    CONSTRAINT zona_pertenece_funcion FOREIGN KEY (funcion_id) REFERENCES funcion_teatro(id),
    CHECK (capacidad BETWEEN 1 AND 10000),
    CHECK (vendidas >= 0 AND vendidas <= capacidad),
    CHECK (precio_centavos BETWEEN 0 AND 1000000)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS compra_entrada (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    funcion_id INT NOT NULL,
    usuario_id INT NULL,
    codigo VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    clave_solicitud CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    sesion_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    comprador_nombre VARCHAR(100) NOT NULL,
    comprador_correo VARCHAR(254) NOT NULL,
    cantidad INT NOT NULL,
    total_centavos INT NOT NULL,
    obra_titulo VARCHAR(200) NOT NULL,
    obra_teatro VARCHAR(180) NOT NULL,
    obra_direccion VARCHAR(255) NOT NULL,
    obra_inicio DATETIME NOT NULL,
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT compra_pertenece_funcion FOREIGN KEY (funcion_id) REFERENCES funcion_teatro(id),
    INDEX compras_sesion (sesion_hash),
    INDEX compras_cuenta (usuario_id),
    CHECK (cantidad BETWEEN 1 AND 10),
    CHECK (total_centavos >= 0)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS pago_entrada (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    compra_id BIGINT NOT NULL UNIQUE,
    referencia VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    importe_centavos INT NOT NULL,
    resultado VARCHAR(20) NOT NULL,
    modo_prueba BOOLEAN NOT NULL DEFAULT TRUE,
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pago_pertenece_compra FOREIGN KEY (compra_id) REFERENCES compra_entrada(id),
    CHECK (resultado IN ('approved','declined')),
    CHECK (importe_centavos >= 0)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS entrada_obra (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    compra_id BIGINT NOT NULL,
    zona_id INT NOT NULL,
    codigo VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    zona_nombre VARCHAR(80) NOT NULL,
    numero INT NOT NULL,
    precio_centavos INT NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'valid',
    utilizada TIMESTAMP NULL,
    UNIQUE KEY localidad_unica (zona_id,numero),
    CONSTRAINT entrada_pertenece_compra FOREIGN KEY (compra_id) REFERENCES compra_entrada(id),
    CONSTRAINT entrada_pertenece_zona FOREIGN KEY (zona_id) REFERENCES zona_funcion(id),
    CHECK (estado IN ('valid','used')),
    CHECK (numero > 0)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4;
