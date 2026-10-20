-- V903: normalise the legacy rows of V900 (profile `local` only).
-- V900 is immutable, so its rows are corrected here instead of being edited:
--   * every teaching assignment ends up with active weights that add up to 100;
--   * the historical rows carry timestamps consistent with their May-July 2026 dates instead of
--     the moment the migration happened to run.
-- The data stays fictitious; only its internal consistency changes.

-- One hundred percent per teaching assignment: 50 + 50 for Matemáticas, 100 for Lengua.
UPDATE evaluaciones SET ponderacion = 50 WHERE id IN (1, 2);
UPDATE evaluaciones SET ponderacion = 100 WHERE id = 3;

-- Assessments were created before the period they belong to (period 2, 2026).
UPDATE evaluaciones SET creado_en = '2026-04-06 08:00:00' WHERE id = 1;
UPDATE evaluaciones SET creado_en = '2026-04-20 08:00:00' WHERE id = 2;
UPDATE evaluaciones SET creado_en = '2026-04-22 08:00:00' WHERE id = 3;

-- Grades are recorded after their assessment and before the next one.
UPDATE calificaciones SET creado_en = '2026-05-08 10:00:00', actualizado_en = '2026-05-08 10:00:00' WHERE id = 1;
UPDATE calificaciones SET creado_en = '2026-05-15 10:00:00', actualizado_en = '2026-05-15 10:00:00' WHERE id = 2;
UPDATE calificaciones SET creado_en = '2026-05-20 10:00:00', actualizado_en = '2026-05-20 10:00:00' WHERE id = 3;

-- Activities are created before their due date.
UPDATE actividades SET creado_en = '2026-05-15 07:30:00' WHERE id = 1;
UPDATE actividades SET creado_en = '2026-06-01 07:30:00' WHERE id = 2;
UPDATE actividades SET creado_en = '2026-06-20 07:30:00' WHERE id = 3;
UPDATE actividades SET creado_en = '2026-07-01 07:30:00' WHERE id = 4;

-- Attendance is recorded on the session date.
UPDATE asistencias SET creado_en = '2026-05-04 12:00:00', actualizado_en = '2026-05-04 12:00:00' WHERE id = 1;
UPDATE asistencias SET creado_en = '2026-05-05 12:00:00', actualizado_en = '2026-05-05 12:00:00' WHERE id = 2;
UPDATE asistencias SET creado_en = '2026-05-06 12:00:00', actualizado_en = '2026-05-06 12:00:00' WHERE id = 3;
UPDATE asistencias SET creado_en = '2026-05-07 12:00:00', actualizado_en = '2026-05-07 12:00:00' WHERE id = 4;
UPDATE asistencias SET creado_en = '2026-05-11 12:00:00', actualizado_en = '2026-05-11 12:00:00' WHERE id = 5;
UPDATE asistencias SET creado_en = '2026-05-12 12:00:00', actualizado_en = '2026-05-12 12:00:00' WHERE id = 6;

-- Deliveries are created when the student submitted them.
UPDATE entregas_actividades SET creado_en = '2026-05-20 10:00:00' WHERE id = 1;
UPDATE entregas_actividades SET creado_en = '2026-06-08 09:30:00' WHERE id = 2;
