package com.sigea.files.service;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.sigea.common.exception.ApiException;
import com.sigea.common.exception.GlobalExceptionHandler;

/**
 * Server-side rules of the delivery attachments: at most five files per delivery, ten megabytes
 * per file, a non-empty body and an extension and MIME type of the academic document set. The
 * whole batch is validated before any byte is written, so a rejected request never leaves a partial
 * upload behind.
 */
@Component
public class FileAttachmentPolicy {

    /** Maximum number of attachments of a single delivery. */
    public static final int MAX_FILES_PER_DELIVERY = 5;

    /** Maximum size of a single attachment: ten megabytes. */
    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "png", "jpg", "jpeg");

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "image/png",
            "image/jpeg");

    private static final String LIMIT_MESSAGE = "A delivery accepts at most five attachments.";
    private static final String EMPTY_MESSAGE = "An empty file cannot be attached.";
    private static final String TOO_LARGE_MESSAGE = "An attachment cannot exceed 10 MB.";
    private static final String TYPE_MESSAGE = "The attachment type is not allowed.";

    /**
     * Validates the whole batch against the rules of the delivery contract.
     *
     * @param incoming the files of the request, in the order the client sent them
     * @param existingCount the attachments the delivery already has
     * @throws ApiException a 400 {@code VALIDATION_ERROR} when any rule fails
     */
    public void validate(List<MultipartFile> incoming, int existingCount) {
        if (incoming == null || incoming.isEmpty()) {
            throw invalid(EMPTY_MESSAGE);
        }
        if (existingCount + incoming.size() > MAX_FILES_PER_DELIVERY) {
            throw invalid(LIMIT_MESSAGE);
        }
        for (MultipartFile file : incoming) {
            validateSingle(file);
        }
    }

    private void validateSingle(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() == 0) {
            throw invalid(EMPTY_MESSAGE);
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw invalid(TOO_LARGE_MESSAGE);
        }
        if (!hasAllowedExtension(file.getOriginalFilename())
                || !hasAllowedMimeType(file.getContentType())) {
            throw invalid(TYPE_MESSAGE);
        }
    }

    private static boolean hasAllowedExtension(String filename) {
        if (filename == null) {
            return false;
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return false;
        }
        return ALLOWED_EXTENSIONS.contains(filename.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    private static boolean hasAllowedMimeType(String contentType) {
        if (contentType == null) {
            return false;
        }
        // A browser may append parameters (charset, boundary); only the media type is compared.
        String mediaType = contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        return ALLOWED_MIME_TYPES.contains(mediaType);
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, GlobalExceptionHandler.VALIDATION_ERROR, message);
    }
}
