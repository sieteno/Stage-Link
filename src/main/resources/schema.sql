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
