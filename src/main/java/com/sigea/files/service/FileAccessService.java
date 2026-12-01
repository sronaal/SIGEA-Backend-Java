package com.sigea.files.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.auth.AuthenticatedActor;
import com.sigea.auth.service.JwtTokenService;
import com.sigea.common.exception.ApiException;
import com.sigea.files.ActivityFile;
import com.sigea.files.SubmissionFile;
import com.sigea.files.repository.ActivityFileRepository;
import com.sigea.files.repository.SubmissionFileRepository;
import com.sigea.teacherworkspace.service.TeacherAssignmentGuard;

/**
 * Read access to an attachment, resolved from the ownership chain
 * {@code file -> submission -> student} for a student and, for a teacher, from
 * {@code file -> submission -> activity -> assignment} or the material chain
 * {@code file -> activity -> assignment}. A file that does not exist or that belongs to somebody
 * else answers 404, never 403, so the existence of a foreign file is not revealed.
 */
@Service
public class FileAccessService {

    private static final String FILE_NOT_FOUND_MESSAGE = "The file was not found.";

    private final SubmissionFileRepository submissionFileRepository;
    private final ActivityFileRepository activityFileRepository;
    private final FileStorageService fileStorageService;

    public FileAccessService(SubmissionFileRepository submissionFileRepository,
            ActivityFileRepository activityFileRepository, FileStorageService fileStorageService) {
        this.submissionFileRepository = submissionFileRepository;
        this.activityFileRepository = activityFileRepository;
        this.fileStorageService = fileStorageService;
    }

    /**
     * @param fileId the file of the route
     * @param actor the actor of the session, read from the validated token
     * @return the stored bytes and metadata, only when the actor may read the file
     * @throws ApiException a 404 when the file is unknown, foreign or missing on disk
     */
    @Transactional(readOnly = true)
    public StoredFile requireReadable(Long fileId, AuthenticatedActor actor) {
        if (!isReadableBy(actor, submissionFileRepository.findWithOwnershipByFileId(fileId))
                && !isMaterialReadableBy(actor, activityFileRepository.findWithOwnershipByFileId(fileId))) {
            throw fileNotFound();
        }
        return fileStorageService.load(fileId);
    }

    private static boolean isReadableBy(AuthenticatedActor actor, List<SubmissionFile> attachments) {
        if (actor == null || attachments.isEmpty()) {
            return false;
        }
        if (JwtTokenService.STUDENT_SCOPE.equals(actor.scope())) {
            return actor.estudianteId() != null && attachments.stream()
                    .anyMatch(attachment -> attachment.getSubmission().getStudent().getId()
                            .equals(actor.estudianteId()));
        }
        if (JwtTokenService.TEACHER_SCOPE.equals(actor.scope())) {
            return ownsByProfessor(actor, attachments.stream()
                    .map(attachment -> attachment.getSubmission().getActivity().getAssignment().getProfesorId())
                    .toList());
        }
        return false;
    }

    /**
     * Materials of an activity are read-only for the professor of the assignment that owns the
     * activity; a student session never reads them through this resolver.
     */
    private static boolean isMaterialReadableBy(AuthenticatedActor actor, List<ActivityFile> materials) {
        if (actor == null || !JwtTokenService.TEACHER_SCOPE.equals(actor.scope()) || materials.isEmpty()) {
            return false;
        }
        return ownsByProfessor(actor, materials.stream()
                .map(material -> material.getActivity().getAssignment().getProfesorId())
                .toList());
    }

    private static boolean ownsByProfessor(AuthenticatedActor actor, List<Long> ownerIds) {
        return actor.usuarioId() != null && ownerIds.stream()
                .anyMatch(professorId -> professorId != null && professorId.equals(actor.usuarioId()));
    }

    private static ApiException fileNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                FILE_NOT_FOUND_MESSAGE);
    }
}
