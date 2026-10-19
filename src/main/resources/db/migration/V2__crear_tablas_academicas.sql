-- V2: academic schema for the guardian-access (OTP) flow.
-- Tables: grupos_academicos, asignaturas, matriculas, asignaciones_docentes.
-- Conventions: MySQL 8, InnoDB, utf8mb4, signed bigint ids, DATETIME(6) temporals, TINYINT(1) booleans.
-- `asignaciones_docentes.profesor_id` is a flat column: `usuarios` is out of scope, so the foreign
-- key is deferred to a later change (PQ-8).

CREATE TABLE grupos_academicos (
  id BIGINT NOT NULL AUTO_INCREMENT,
  grado VARCHAR(10) NOT NULL,
  grupo VARCHAR(10) NOT NULL,
  anio_lectivo INT NOT NULL,
  creado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_grupos_academicos_grado_grupo_anio (grado, grupo, anio_lectivo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE asignaturas (
  id BIGINT NOT NULL AUTO_INCREMENT,
  nombre VARCHAR(100) NOT NULL,
  creado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_asignaturas_nombre (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE matriculas (
  id BIGINT NOT NULL AUTO_INCREMENT,
  estudiante_id BIGINT NOT NULL,
  grupo_id BIGINT NOT NULL,
  periodo INT NOT NULL,
  estado VARCHAR(20) NOT NULL,
  creado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_matriculas_estudiante_grupo_periodo (estudiante_id, grupo_id, periodo),
  KEY idx_matriculas_estudiante_estado (estudiante_id, estado),
  KEY idx_matriculas_grupo (grupo_id),
  CONSTRAINT fk_matriculas_estudiante FOREIGN KEY (estudiante_id) REFERENCES estudiantes (id),
  CONSTRAINT fk_matriculas_grupo FOREIGN KEY (grupo_id) REFERENCES grupos_academicos (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE asignaciones_docentes (
  id BIGINT NOT NULL AUTO_INCREMENT,
  profesor_id BIGINT NULL,
  grupo_id BIGINT NOT NULL,
  asignatura_id BIGINT NOT NULL,
  creado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_asignaciones_docentes_grupo_asignatura (grupo_id, asignatura_id),
  KEY idx_asignaciones_docentes_asignatura (asignatura_id),
  CONSTRAINT fk_asignaciones_docentes_grupo FOREIGN KEY (grupo_id) REFERENCES grupos_academicos (id),
  CONSTRAINT fk_asignaciones_docentes_asignatura FOREIGN KEY (asignatura_id) REFERENCES asignaturas (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
