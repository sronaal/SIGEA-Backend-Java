-- V4: activities schema for the guardian-access (OTP) flow.
-- Tables: actividades, entregas_actividades.
-- Conventions: MySQL 8, InnoDB, utf8mb4, signed bigint ids, DATETIME(6) temporals, TINYINT(1) booleans.
-- The submission state is derived (no column): no row -> PENDIENTE, row without grade -> ENTREGADA,
-- row with grade -> CALIFICADA.

CREATE TABLE actividades (
  id BIGINT NOT NULL AUTO_INCREMENT,
  asignacion_id BIGINT NOT NULL,
  titulo VARCHAR(150) NOT NULL,
  descripcion TEXT NULL,
  fecha_limite DATE NULL,
  estado VARCHAR(20) NOT NULL,
  creado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_actividades_asignacion_estado (asignacion_id, estado),
  CONSTRAINT fk_actividades_asignacion FOREIGN KEY (asignacion_id) REFERENCES asignaciones_docentes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE entregas_actividades (
  id BIGINT NOT NULL AUTO_INCREMENT,
  actividad_id BIGINT NOT NULL,
  estudiante_id BIGINT NOT NULL,
  contenido TEXT NULL,
  archivo_ref VARCHAR(255) NULL,
  fecha_entrega DATETIME(6) NULL,
  nota DECIMAL(2,1) NULL,
  observacion VARCHAR(500) NULL,
  creado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_entregas_actividades_actividad_estudiante (actividad_id, estudiante_id),
  KEY idx_entregas_actividades_estudiante (estudiante_id),
  CONSTRAINT fk_entregas_actividades_actividad FOREIGN KEY (actividad_id) REFERENCES actividades (id),
  CONSTRAINT fk_entregas_actividades_estudiante FOREIGN KEY (estudiante_id) REFERENCES estudiantes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
