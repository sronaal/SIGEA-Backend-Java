-- V1: auth schema for the guardian-access (OTP) flow.
-- Tables: estudiantes, acudientes, estudiantes_acudientes, codigos_otp (`usuarios` is out of scope).
-- Conventions: MySQL 8, InnoDB, utf8mb4, signed bigint ids, DATETIME(6) temporals, TINYINT(1) booleans.

CREATE TABLE estudiantes (
  id BIGINT NOT NULL AUTO_INCREMENT,
  tipo_documento VARCHAR(20) NOT NULL,
  numero_documento VARCHAR(20) NOT NULL,
  nombres VARCHAR(100) NOT NULL,
  apellidos VARCHAR(100) NOT NULL,
  correo_institucional VARCHAR(255) NULL,
  estado VARCHAR(20) NOT NULL,
  creado_en DATETIME(6) NOT NULL,
  actualizado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_estudiantes_numero_documento (numero_documento)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE acudientes (
  id BIGINT NOT NULL AUTO_INCREMENT,
  nombres VARCHAR(100) NOT NULL,
  apellidos VARCHAR(100) NOT NULL,
  correo_contacto VARCHAR(255) NOT NULL,
  telefono VARCHAR(20) NULL,
  creado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_acudientes_correo_contacto (correo_contacto)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE estudiantes_acudientes (
  id BIGINT NOT NULL AUTO_INCREMENT,
  estudiante_id BIGINT NOT NULL,
  acudiente_id BIGINT NOT NULL,
  activo TINYINT(1) NOT NULL DEFAULT 1,
  creado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_estudiantes_acudientes (estudiante_id, acudiente_id),
  KEY idx_ea_acudiente (acudiente_id),
  CONSTRAINT fk_ea_estudiante FOREIGN KEY (estudiante_id) REFERENCES estudiantes (id),
  CONSTRAINT fk_ea_acudiente FOREIGN KEY (acudiente_id) REFERENCES acudientes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE codigos_otp (
  id BIGINT NOT NULL AUTO_INCREMENT,
  estudiante_id BIGINT NOT NULL,
  acudiente_id BIGINT NOT NULL,
  codigo_hash VARCHAR(64) NOT NULL,
  expira_en DATETIME(6) NOT NULL,
  intentos INT NOT NULL DEFAULT 0,
  consumido TINYINT(1) NOT NULL DEFAULT 0,
  creado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_codigos_otp_lookup (estudiante_id, acudiente_id, consumido),
  CONSTRAINT fk_otp_estudiante FOREIGN KEY (estudiante_id) REFERENCES estudiantes (id),
  CONSTRAINT fk_otp_acudiente FOREIGN KEY (acudiente_id) REFERENCES acudientes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
