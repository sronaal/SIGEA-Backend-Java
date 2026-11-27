-- V7: add type and weighting to activities (PostgreSQL).
-- Parallel of db/migration/V7. PostgreSQL has no `AFTER` clause; column order is irrelevant.
-- Existing rows default the type to 'TAREA'.

ALTER TABLE actividades
  ADD COLUMN tipo VARCHAR(20) NOT NULL DEFAULT 'TAREA',
  ADD COLUMN ponderacion INT NULL,
  ADD COLUMN actualizado_en TIMESTAMP(6) NULL;

ALTER TABLE actividades
  ADD CONSTRAINT chk_actividades_tipo
  CHECK (tipo IN ('TAREA', 'ACTIVIDAD', 'TALLER', 'PROYECTO'));

CREATE INDEX idx_actividades_asignacion_tipo
  ON actividades (asignacion_id, tipo);
