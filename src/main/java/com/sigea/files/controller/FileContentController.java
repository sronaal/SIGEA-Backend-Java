package com.sigea.files.controller;

import java.nio.charset.StandardCharsets;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sigea.auth.AuthenticatedActor;
import com.sigea.files.service.FileAccessService;
import com.sigea.files.service.StoredFile;

/**
 * Binary access to an attachment. A student may read only the files of its own deliveries and a
 * teacher only the files of the deliveries of its own assignments; a foreign or unknown file
 * answers 404. The download is served as an attachment and the preview inline, both with the stored
 * MIME type and size and the original filename.
 */
@RestController
@RequestMapping("/api/v1/files")
public class FileContentController {

    private static final MediaType DEFAULT_MEDIA_TYPE = MediaType.APPLICATION_OCTET_STREAM;

    private final FileAccessService fileAccessService;

    public FileContentController(FileAccessService fileAccessService) {
        this.fileAccessService = fileAccessService;
    }

    /** Streams the file as a download. */
    @GetMapping("/{fileId}")
    public ResponseEntity<Resource> download(@AuthenticationPrincipal Jwt jwt, @PathVariable Long fileId) {
        return respond(fileAccessService.requireReadable(fileId, AuthenticatedActor.from(jwt)), true);
    }

    /** Streams the file for an inline preview. */
    @GetMapping("/{fileId}/preview")
    public ResponseEntity<Resource> preview(@AuthenticationPrincipal Jwt jwt, @PathVariable Long fileId) {
        return respond(fileAccessService.requireReadable(fileId, AuthenticatedActor.from(jwt)), false);
    }

    private static ResponseEntity<Resource> respond(StoredFile file, boolean attachment) {
        ContentDisposition disposition = (attachment ? ContentDisposition.attachment()
                : ContentDisposition.inline())
                .filename(file.nombreOriginal(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaType(file.mimeType()))
                .contentLength(file.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource(file.path()));
    }

    private static MediaType mediaType(String mimeType) {
        if (mimeType == null || mimeType.isBlank()) {
            return DEFAULT_MEDIA_TYPE;
        }
        try {
            return MediaType.parseMediaType(mimeType);
        } catch (IllegalArgumentException exception) {
            return DEFAULT_MEDIA_TYPE;
        }
    }
}
