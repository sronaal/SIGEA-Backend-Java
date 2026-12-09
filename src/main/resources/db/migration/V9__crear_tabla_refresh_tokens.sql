-- V9: refresh tokens of the application session.
-- The access token stays short lived (one hour). The client renews it with an opaque,
-- single-use refresh token stored only as a SHA-256 hash, so a leaked database row can never be
-- replayed. Rotation: a refresh revokes the presented row and stores a new one in the same
-- transaction, which bounds the life of any single token.

CREATE TABLE refresh_tokens (
  id BIGINT NOT NULL AUTO_INCREMENT,
  usuario_id BIGINT NOT NULL,
  token_hash VARCHAR(64) NOT NULL,
  expira_en DATETIME(6) NOT NULL,
  revocado TINYINT(1) NOT NULL DEFAULT 0,
  creado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_refresh_tokens_hash (token_hash),
  KEY idx_refresh_tokens_usuario (usuario_id),
  CONSTRAINT fk_refresh_tokens_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
