-- V901: fictitious accounts of the local seed (profile `local` only).
-- Password of both accounts: Sigea#2026 (BCrypt cost 10, salt embedded in the hash).
-- `estudiantes` id 1 already exists from V900; the student account is linked to it.
-- `asignaciones_docentes` 1 and 2 (created in V900 with professor_id NULL) are assigned to the
-- teacher account.
-- `creado_en` / `actualizado_en` have no database default, so every INSERT provides the
-- timestamps explicitly.

INSERT INTO usuarios (id, correo, password_hash, rol, estado, estudiante_id, creado_en, actualizado_en, ultimo_acceso_en) VALUES
  (1, 'juan.perez@sigea.local',      '$2a$10$41Kw1LnQQhAyxwA3WiWIBOyetPc4GNIpSzB26pnysM3VT3AzHkSd.', 'ESTUDIANTE', 'ACTIVO', 1,    NOW(6), NOW(6), NULL),
  (2, 'andres.rodriguez@sigea.local', '$2a$10$41Kw1LnQQhAyxwA3WiWIBOyetPc4GNIpSzB26pnysM3VT3AzHkSd.', 'PROFESOR',   'ACTIVO', NULL, NOW(6), NOW(6), NULL);

UPDATE asignaciones_docentes SET profesor_id = 2 WHERE id IN (1, 2);
