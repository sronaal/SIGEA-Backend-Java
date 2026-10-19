-- V5: accounts of students and teachers (login by e-mail and password).
-- Table: usuarios. It closes PQ-8: `asignaciones_docentes.profesor_id` now references
-- `usuarios(id)`. Same conventions as V1..V4 (InnoDB, utf8mb4, signed bigint ids,
-- DATETIME(6) temporals, VARCHAR(20) domain enums).

CREATE TABLE usuarios (
  id BIGINT NOT NULL AUTO_INCREMENT,
  correo VARCHAR(255) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  rol VARCHAR(20) NOT NULL,
  estado VARCHAR(20) NOT NULL DEFAULT 'ACTIVO',
  estudiante_id BIGINT NULL,
  creado_en DATETIME(6) NOT NULL,
  actualizado_en DATETIME(6) NOT NULL,
  ultimo_acceso_en DATETIME(6) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_usuarios_correo (correo),
  UNIQUE KEY uk_usuarios_estudiante (estudiante_id),
  KEY idx_usuarios_rol_estado (rol, estado),
  CONSTRAINT fk_usuarios_estudiante FOREIGN KEY (estudiante_id) REFERENCES estudiantes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- PQ-8: the flat column stops being flat. The existing rows keep `profesor_id` NULL,
-- so the foreign key is valid without a backfill.
ALTER TABLE asignaciones_docentes
  ADD CONSTRAINT fk_asignaciones_docentes_profesor
  FOREIGN KEY (profesor_id) REFERENCES usuarios (id);
