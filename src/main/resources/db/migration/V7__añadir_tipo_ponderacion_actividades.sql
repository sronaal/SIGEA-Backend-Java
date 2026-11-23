-- V7: Añadir tipo y ponderación a actividades
-- El valor por defecto para actividades existentes será 'TAREA'.

ALTER TABLE actividades
  ADD COLUMN tipo VARCHAR(20) NOT NULL DEFAULT 'TAREA' AFTER titulo,
  ADD COLUMN ponderacion INT NULL AFTER tipo,
  ADD COLUMN actualizado_en DATETIME(6) NULL;

-- Asegurar integridad de valores para el tipo
ALTER TABLE actividades
  ADD CONSTRAINT chk_actividades_tipo
  CHECK (tipo IN ('TAREA', 'ACTIVIDAD', 'TALLER', 'PROYECTO'));

CREATE INDEX idx_actividades_asignacion_tipo
  ON actividades (asignacion_id, tipo);
