package com.sigea.files.controller;

import com.sigea.auth.AuthenticatedActor;
import com.sigea.common.exception.ApiException;
import com.sigea.files.dto.FileMetadata;
import com.sigea.files.service.SubmissionFileManagementService;
import com.sigea.security.RestAccessDeniedHandler;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * The attachments of a delivery, as seen by its student. The student always comes from the
 * validated token ({@code AuthenticatedActor}), never from a parameter of the request.
 */
@RestController
@RequestMapping("/api/v1/students/me/deliveries")
public class SubmissionFileController {

    private final SubmissionFileManagementService fileManagementService;

    public SubmissionFileController(SubmissionFileManagementService fileManagementService) {
        this.fileManagementService = fileManagementService;
    }

    /** Uploads one or more files to a delivery of the student. */
    @PostMapping("/{submissionId}/files")
    public ResponseEntity<List<FileMetadata>> uploadFiles(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long submissionId,
            @RequestParam("file") List<MultipartFile> files) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(fileManagementService.uploadFiles(submissionId, studentId(jwt), files));
    }

    /** The attachments of a delivery of the student. */
    @GetMapping("/{submissionId}/files")
    public ResponseEntity<List<FileMetadata>> listFiles(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long submissionId) {
        return ResponseEntity.ok(fileManagementService.getFilesForSubmission(submissionId, studentId(jwt)));
    }

    /** Removes one attachment of a delivery of the student. */
    @DeleteMapping("/{submissionId}/files/{fileId}")
    public ResponseEntity<Void> deleteFile(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long submissionId,
            @PathVariable Long fileId) {
        fileManagementService.deleteSubmissionFile(submissionId, fileId, studentId(jwt));
        return ResponseEntity.noContent().build();
    }

    private static Long studentId(Jwt jwt) {
        Long studentId = AuthenticatedActor.from(jwt).estudianteId();
        if (studentId == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, RestAccessDeniedHandler.ACCESS_DENIED,
                    "A student session is required.");
        }
        return studentId;
    }
}
