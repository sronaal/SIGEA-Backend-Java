-- V3: grading schema for the guardian-access (OTP) flow.
-- Tables: evaluaciones, calificaciones, asistencias.
-- Conventions: MySQL 8, InnoDB, utf8mb4, signed bigint ids, DATETIME(6) temporals, TINYINT(1) booleans.
-- Grades are DECIMAL(2,1) (0.0 - 5.0, one decimal); the entities must declare precision=2, scale=1.

CREATE TABLE evaluaciones (
  id BIGINT NOT NULL AUTO_INCREMENT,
  asignacion_id BIGINT NOT NULL,
  nombre VARCHAR(150) NOT NULL,
  ponderacion INT NOT NULL,
  periodo INT NULL,
  activa TINYINT(1) NOT NULL DEFAULT 1,
  creado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_evaluaciones_asignacion_activa (asignacion_id, activa),
  CONSTRAINT fk_evaluaciones_asignacion FOREIGN KEY (asignacion_id) REFERENCES asignaciones_docentes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE calificaciones (
  id BIGINT NOT NULL AUTO_INCREMENT,
  evaluacion_id BIGINT NOT NULL,
  estudiante_id BIGINT NOT NULL,
  nota DECIMAL(2,1) NOT NULL,
  creado_en DATETIME(6) NOT NULL,
  actualizado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_calificaciones_estudiante_evaluacion (estudiante_id, evaluacion_id),
  KEY idx_calificaciones_evaluacion (evaluacion_id),
  CONSTRAINT fk_calificaciones_evaluacion FOREIGN KEY (evaluacion_id) REFERENCES evaluaciones (id),
  CONSTRAINT fk_calificaciones_estudiante FOREIGN KEY (estudiante_id) REFERENCES estudiantes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE asistencias (
  id BIGINT NOT NULL AUTO_INCREMENT,
  estudiante_id BIGINT NOT NULL,
  asignacion_id BIGINT NOT NULL,
  fecha DATE NOT NULL,
  estado VARCHAR(20) NOT NULL,
  creado_en DATETIME(6) NOT NULL,
  actualizado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_asistencias_estudiante_asignacion_fecha (estudiante_id, asignacion_id, fecha),
  KEY idx_asistencias_asignacion (asignacion_id),
  CONSTRAINT fk_asistencias_estudiante FOREIGN KEY (estudiante_id) REFERENCES estudiantes (id),
  CONSTRAINT fk_asistencias_asignacion FOREIGN KEY (asignacion_id) REFERENCES asignaciones_docentes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
