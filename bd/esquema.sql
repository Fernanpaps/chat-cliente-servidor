-- Esquema de la base de datos del chat (MySQL 8).
-- Responsable: Integrante 3.
--
-- Para crearla: abrir MySQL Workbench (o la consola de mysql) y ejecutar este archivo.
--   mysql -u root -p < bd/esquema.sql
-- Se puede ejecutar varias veces: solo crea lo que falta y no borra datos.
--
-- Los usuarios se identifican por su nombre de usuario (no cambia nunca),
-- asi las demas tablas guardan directamente el nombre y no hace falta un id.
-- El Chat de Usuarios NO tiene tabla: es temporal y vive en la memoria del servidor.

CREATE DATABASE IF NOT EXISTS chat CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE chat;

-- ------------------------------------------------------------------
-- Integrante 4 - Cuentas, intentos fallidos y bloqueo
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS usuarios (
    usuario             VARCHAR(30)  NOT NULL,
    contrasena_hash     VARCHAR(255) NOT NULL,          -- nunca la contrasena en texto plano
    pregunta_seguridad  VARCHAR(200) NULL,              -- para recuperar el acceso
    respuesta_hash      VARCHAR(255) NULL,
    intentos_fallidos   INT          NOT NULL DEFAULT 0,
    bloqueado           BOOLEAN      NOT NULL DEFAULT FALSE,
    fecha_bloqueo       DATETIME     NULL,
    creado_en           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ultima_conexion     DATETIME     NULL,
    PRIMARY KEY (usuario)
) ENGINE=InnoDB;

-- ------------------------------------------------------------------
-- Integrante 7 - Invitaciones de amistad y amistades
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS invitaciones_amistad (
    id              INT          NOT NULL AUTO_INCREMENT,
    remitente       VARCHAR(30)  NOT NULL,
    destinatario    VARCHAR(30)  NOT NULL,
    estado          ENUM('PENDIENTE','ACEPTADA','RECHAZADA') NOT NULL DEFAULT 'PENDIENTE',
    fecha           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_respuesta DATETIME     NULL,
    PRIMARY KEY (id),
    INDEX idx_inv_amistad_destino (destinatario, estado),
    CONSTRAINT fk_inv_amistad_remitente    FOREIGN KEY (remitente)    REFERENCES usuarios (usuario) ON DELETE CASCADE,
    CONSTRAINT fk_inv_amistad_destinatario FOREIGN KEY (destinatario) REFERENCES usuarios (usuario) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Cada amistad se guarda una sola vez (quien invito en usuario_a); las consultas buscan en los dos ordenes.
CREATE TABLE IF NOT EXISTS amistades (
    usuario_a   VARCHAR(30) NOT NULL,
    usuario_b   VARCHAR(30) NOT NULL,
    desde       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (usuario_a, usuario_b),
    INDEX idx_amistades_b (usuario_b),
    CONSTRAINT fk_amistades_a FOREIGN KEY (usuario_a) REFERENCES usuarios (usuario) ON DELETE CASCADE,
    CONSTRAINT fk_amistades_b FOREIGN KEY (usuario_b) REFERENCES usuarios (usuario) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ------------------------------------------------------------------
-- Integrante 8 - Chat de Amigos (persistente, tambien a desconectados)
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mensajes_amigos (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    remitente     VARCHAR(30) NOT NULL,
    destinatario  VARCHAR(30) NOT NULL,
    texto         TEXT        NOT NULL,
    fecha         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    entregado     BOOLEAN     NOT NULL DEFAULT FALSE,   -- FALSE = el destinatario aun no lo recibe
    invitacion_grupo INT      NULL,                     -- si el mensaje es una invitacion a un grupo (id en invitaciones_grupo)
    PRIMARY KEY (id),
    INDEX idx_msg_amigos_conversacion (remitente, destinatario, fecha),
    INDEX idx_msg_amigos_pendientes (destinatario, entregado),
    CONSTRAINT fk_msg_amigos_remitente    FOREIGN KEY (remitente)    REFERENCES usuarios (usuario) ON DELETE CASCADE,
    CONSTRAINT fk_msg_amigos_destinatario FOREIGN KEY (destinatario) REFERENCES usuarios (usuario) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ------------------------------------------------------------------
-- Integrante 9 - Grupos, miembros e invitaciones de grupo
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS grupos (
    id          INT         NOT NULL AUTO_INCREMENT,
    nombre      VARCHAR(50) NOT NULL,
    dueno       VARCHAR(30) NOT NULL,
    creado_en   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_grupos_dueno FOREIGN KEY (dueno) REFERENCES usuarios (usuario)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS miembros_grupo (
    grupo_id    INT         NOT NULL,
    usuario     VARCHAR(30) NOT NULL,
    desde       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (grupo_id, usuario),
    INDEX idx_miembros_usuario (usuario),
    CONSTRAINT fk_miembros_grupo   FOREIGN KEY (grupo_id) REFERENCES grupos (id)        ON DELETE CASCADE,
    CONSTRAINT fk_miembros_usuario FOREIGN KEY (usuario)  REFERENCES usuarios (usuario) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Las invitaciones PENDIENTES cuentan para el minimo de 3 integrantes.
CREATE TABLE IF NOT EXISTS invitaciones_grupo (
    id              INT          NOT NULL AUTO_INCREMENT,
    grupo_id        INT          NOT NULL,
    invitado        VARCHAR(30)  NOT NULL,
    invitado_por    VARCHAR(30)  NOT NULL,
    estado          ENUM('PENDIENTE','ACEPTADA','RECHAZADA') NOT NULL DEFAULT 'PENDIENTE',
    fecha           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_respuesta DATETIME     NULL,
    PRIMARY KEY (id),
    INDEX idx_inv_grupo_invitado (invitado, estado),
    INDEX idx_inv_grupo_grupo (grupo_id, estado),
    CONSTRAINT fk_inv_grupo_grupo    FOREIGN KEY (grupo_id)     REFERENCES grupos (id)        ON DELETE CASCADE,
    CONSTRAINT fk_inv_grupo_invitado FOREIGN KEY (invitado)     REFERENCES usuarios (usuario) ON DELETE CASCADE,
    CONSTRAINT fk_inv_grupo_por      FOREIGN KEY (invitado_por) REFERENCES usuarios (usuario) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ------------------------------------------------------------------
-- Integrante 10 - Chat de Grupos (historial completo)
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mensajes_grupo (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    grupo_id    INT         NOT NULL,
    remitente   VARCHAR(30) NOT NULL,
    texto       TEXT        NOT NULL,
    fecha       DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    INDEX idx_msg_grupo_grupo (grupo_id, fecha),
    CONSTRAINT fk_msg_grupo_grupo     FOREIGN KEY (grupo_id)  REFERENCES grupos (id)        ON DELETE CASCADE,
    CONSTRAINT fk_msg_grupo_remitente FOREIGN KEY (remitente) REFERENCES usuarios (usuario) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ------------------------------------------------------------------
-- Integrante 3 - Log de TODO lo que pasa en el servidor
-- (sin llaves foraneas: el log se conserva aunque cambien los datos)
-- ------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS log_eventos (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    fecha        DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    categoria    VARCHAR(30)   NOT NULL,               -- RED, ACCESO, AMISTADES, GRUPOS...
    usuario      VARCHAR(30)   NULL,
    descripcion  VARCHAR(1000) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_log_fecha (fecha),
    INDEX idx_log_usuario (usuario, fecha)
) ENGINE=InnoDB;
