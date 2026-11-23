package com.sigea.files.service;

import java.nio.file.Path;

/**
 * A file resolved from the database and checked on disk, ready to be streamed back by the
 * download and preview endpoints.
 *
 * @param path the absolute path of the stored bytes
 * @param nombreOriginal the filename the client uploaded
 * @param mimeType the stored MIME type
 * @param size the stored size in bytes
 */
public record StoredFile(Path path, String nombreOriginal, String mimeType, long size) {
}
