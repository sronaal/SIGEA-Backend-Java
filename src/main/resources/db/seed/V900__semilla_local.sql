-- V900: local-only seed (profile `local` only). Never applied in test or prod because
-- `spring.flyway.locations` includes `classpath:db/seed` exclusively in the `local` profile.
-- All the data is fictitious (specification §13): one student, one guardian, one enrollment,
-- two subjects with their assignments, three assessments (weights 40 + 30 + 30 = 100%),
-- grades, attendance, published activities and two deliveries.
-- `creado_en` / `actualizado_en` have no database default, so every INSERT provides the
-- timestamps explicitly.

INSERT INTO estudiantes (id, tipo_documento, numero_documento, nombres, apellidos, correo_institucional, estado, creado_en, actualizado_en) VALUES
  (1, 'TARJETA_IDENTIDAD', '1000000001', 'Juan', 'Pérez', 'juan.perez@sigea.local', 'ACTIVO', NOW(6), NOW(6));

INSERT INTO acudientes (id, nombres, apellidos, correo_contacto, telefono, creado_en) VALUES
  (1, 'María', 'Pérez', 'maria.perez@example.com', NULL, NOW(6));

INSERT INTO estudiantes_acudientes (id, estudiante_id, acudiente_id, activo, creado_en) VALUES
  (1, 1, 1, 1, NOW(6));

INSERT INTO grupos_academicos (id, grado, grupo, anio_lectivo, creado_en) VALUES
  (1, '8', 'A', 2026, NOW(6));

INSERT INTO asignaturas (id, nombre, creado_en) VALUES
  (1, 'Matemáticas', NOW(6)),
  (2, 'Lengua Castellana', NOW(6));

INSERT INTO matriculas (id, estudiante_id, grupo_id, periodo, estado, creado_en) VALUES
  (1, 1, 1, 2, 'ACTIVA', NOW(6));

INSERT INTO asignaciones_docentes (id, profesor_id, grupo_id, asignatura_id, creado_en) VALUES
  (1, NULL, 1, 1, NOW(6)),
  (2, NULL, 1, 2, NOW(6));

INSERT INTO evaluaciones (id, asignacion_id, nombre, ponderacion, periodo, activa, creado_en) VALUES
  (1, 1, 'Parcial 1', 40, 2, 1, NOW(6)),
  (2, 1, 'Trabajo en clase', 30, 2, 1, NOW(6)),
  (3, 2, 'Ensayo', 30, 2, 1, NOW(6));

-- Weighted average: (4.5 * 40 + 4.0 * 30 + 4.0 * 30) / 100 = 4.2 (DEFINITIVE).
INSERT INTO calificaciones (id, evaluacion_id, estudiante_id, nota, creado_en, actualizado_en) VALUES
  (1, 1, 1, 4.5, NOW(6), NOW(6)),
  (2, 2, 1, 4.0, NOW(6), NOW(6)),
  (3, 3, 1, 4.0, NOW(6), NOW(6));

-- Attendance: 5 of 6 sessions attended (TARDE counts as attended) -> 83%.
INSERT INTO asistencias (id, estudiante_id, asignacion_id, fecha, estado, creado_en, actualizado_en) VALUES
  (1, 1, 1, '2026-05-04', 'PRESENTE', NOW(6), NOW(6)),
  (2, 1, 1, '2026-05-05', 'PRESENTE', NOW(6), NOW(6)),
  (3, 1, 1, '2026-05-06', 'PRESENTE', NOW(6), NOW(6)),
  (4, 1, 1, '2026-05-07', 'TARDE', NOW(6), NOW(6)),
  (5, 1, 2, '2026-05-11', 'PRESENTE', NOW(6), NOW(6)),
  (6, 1, 2, '2026-05-12', 'AUSENTE', NOW(6), NOW(6));

INSERT INTO actividades (id, asignacion_id, titulo, descripcion, fecha_limite, estado, creado_en) VALUES
  (1, 1, 'Ejercicios de fracciones', 'Repasar las fracciones impropias y operar entre ellas.', '2026-05-22', 'PUBLICADA', NOW(6)),
  (2, 2, 'Ensayo sobre el Quijote', 'Ensayo argumentativo de tres páginas.', '2026-06-10', 'PUBLICADA', NOW(6)),
  (3, 2, 'Cuento corto', 'Relato original de al menos mil palabras.', '2026-07-01', 'PUBLICADA', NOW(6)),
  (4, 1, 'Recuperación de indistinto', 'Actividad de recuperatorio, aún no publicada.', '2026-07-15', 'BORRADOR', NOW(6));

-- Delivery state is derived: id 1 without grade -> ENTREGADA, id 2 with grade -> CALIFICADA.
-- Activity 3 has no delivery -> PENDIENTE.
INSERT INTO entregas_actividades (id, actividad_id, estudiante_id, contenido, archivo_ref, fecha_entrega, nota, observacion, creado_en) VALUES
  (1, 1, 1, 'Entrego los ejercicios resueltos.', NULL, '2026-05-20 10:00:00', NULL, NULL, NOW(6)),
  (2, 2, 1, 'Adjunto el ensayo en el classroom.', NULL, '2026-06-08 09:30:00', 4.5, 'Buen desarrollo del argumento.', NOW(6));
