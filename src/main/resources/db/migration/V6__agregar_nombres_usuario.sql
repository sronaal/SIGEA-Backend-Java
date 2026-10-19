-- V6: names of the account holder, exposed by the login of a teacher.
-- Table: usuarios. V5 only linked students, so a teacher session had no name to return.
-- Both columns are nullable: students keep resolving their name through `estudiante_id`
-- and the previous rows have no name to backfill.

ALTER TABLE usuarios
  ADD COLUMN nombres VARCHAR(100) NULL AFTER correo,
  ADD COLUMN apellidos VARCHAR(100) NULL AFTER nombres;
