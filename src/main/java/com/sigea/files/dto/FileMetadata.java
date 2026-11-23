package com.sigea.files.dto;

import java.time.LocalDateTime;

public record FileMetadata(
    Long id,
    String nombreOriginal,
    String mimeType,
    Long tamanoBytes,
    LocalDateTime creadoEn
) {}
