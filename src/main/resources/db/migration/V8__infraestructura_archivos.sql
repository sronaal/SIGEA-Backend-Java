-- V8: Infraestructura para archivos de entrega
-- Tablas: archivos (metadatos), entrega_archivos (relación muchos-a-muchos), actividad_archivos (materiales del profesor).

CREATE TABLE archivos (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  nombre_original VARCHAR(255) NOT NULL,
  nombre_almacenado VARCHAR(255) NOT NULL UNIQUE,
  mime_type     VARCHAR(150) NOT NULL,
  tamano_bytes  BIGINT NOT NULL,
  hash_sha256   CHAR(64) NOT NULL,
  ruta_relativa VARCHAR(500) NOT NULL,
  creado_en     DATETIME(6) NOT NULL,
  INDEX idx_archivos_hash (hash_sha256)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE entrega_archivos (
  entrega_id BIGINT NOT NULL,
  archivo_id BIGINT NOT NULL,
  PRIMARY KEY (entrega_id, archivo_id),
  CONSTRAINT fk_ea_entrega FOREIGN KEY (entrega_id)
    REFERENCES entregas_actividades (id) ON DELETE CASCADE,
  CONSTRAINT fk_ea_archivo FOREIGN KEY (archivo_id)
    REFERENCES archivos (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE actividad_archivos (
  actividad_id BIGINT NOT NULL,
  archivo_id   BIGINT NOT NULL,
  PRIMARY KEY (actividad_id, archivo_id),
  CONSTRAINT fk_aa_actividad FOREIGN KEY (actividad_id)
    REFERENCES actividades (id) ON DELETE CASCADE,
  CONSTRAINT fk_aa_archivo FOREIGN KEY (archivo_id)
    REFERENCES archivos (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Auditoría de calificación
ALTER TABLE entregas_actividades
  ADD COLUMN actualizado_en DATETIME(6) NULL,
  ADD COLUMN calificado_en DATETIME(6) NULL,
  ADD COLUMN calificado_por BIGINT NULL;
