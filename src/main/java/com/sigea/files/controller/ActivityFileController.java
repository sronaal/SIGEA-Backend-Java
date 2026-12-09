package com.sigea.files.controller;

import com.sigea.auth.AuthenticatedActor;
import com.sigea.files.dto.FileMetadata;
import com.sigea.files.service.ActivityFileManagementService;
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
 * The materials of an activity, as seen by its professor. The professor always comes from the
 * validated token ({@code AuthenticatedActor}), never from a parameter of the request.
 */
@RestController
@RequestMapping("/api/v1/activities/{activityId}/files")
public class ActivityFileController {

    private final ActivityFileManagementService fileManagementService;

    public ActivityFileController(ActivityFileManagementService fileManagementService) {
        this.fileManagementService = fileManagementService;
    }

    /** Uploads one or more materials to an activity of the professor. */
    @PostMapping
    public ResponseEntity<List<FileMetadata>> uploadFiles(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long activityId,
            @RequestParam("file") List<MultipartFile> files) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(fileManagementService.uploadFiles(activityId, professorId(jwt), files));
    }

    /** The materials of an activity of the professor. */
    @GetMapping
    public ResponseEntity<List<FileMetadata>> listFiles(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long activityId) {
        return ResponseEntity.ok(fileManagementService.getFilesForActivity(activityId, professorId(jwt)));
    }

    /** Removes one material of an activity of the professor. */
    @DeleteMapping("/{fileId}")
    public ResponseEntity<Void> deleteFile(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long activityId,
            @PathVariable Long fileId) {
        fileManagementService.deleteActivityFile(activityId, fileId, professorId(jwt));
        return ResponseEntity.noContent().build();
    }

    private static Long professorId(Jwt jwt) {
        return AuthenticatedActor.from(jwt).usuarioId();
    }
}
