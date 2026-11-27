-- V6: names of the account holder, exposed by the login of a teacher (PostgreSQL).
-- Parallel of db/migration/V6. PostgreSQL has no `AFTER` clause, so the columns are appended;
-- column order is irrelevant to Hibernate and to the queries.
-- Both columns are nullable: students keep resolving their name through `estudiante_id`.

ALTER TABLE usuarios
  ADD COLUMN nombres VARCHAR(100) NULL,
  ADD COLUMN apellidos VARCHAR(100) NULL;
