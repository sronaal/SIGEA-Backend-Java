package com.sigea.files.service;

import com.sigea.common.exception.ApiException;
import com.sigea.files.FileEntity;
import com.sigea.files.SubmissionFile;
import com.sigea.files.SubmissionFileId;
import com.sigea.files.dto.FileMetadata;
import com.sigea.files.repository.FileRepository;
import com.sigea.files.repository.SubmissionFileRepository;
import com.sigea.submissions.Submission;
import com.sigea.submissions.SubmissionErrorCodes;
import com.sigea.submissions.repository.SubmissionRepository;
import com.sigea.teacherworkspace.service.TeacherAssignmentGuard;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Attachments of a delivery as seen by its student. Every operation resolves the delivery from the
 * route and checks that the student of the session owns it; a foreign or unknown delivery answers
 * 404, never 403, so its existence is not revealed. The upload validates the whole batch before
 * writing anything and never attaches a file to a delivery that is already graded.
 */
@Service
public class SubmissionFileManagementService {

    /** The delivery is already graded, so its attachments are frozen. */
    public static final String SUBMISSION_ALREADY_GRADED = SubmissionErrorCodes.SUBMISSION_ALREADY_GRADED;

    private static final String SUBMISSION_NOT_FOUND_MESSAGE = "The delivery was not found.";
    private static final String ATTACHMENT_NOT_FOUND_MESSAGE = "The attachment was not found.";
    private static final String GRADED_MESSAGE = "A graded delivery cannot receive more attachments.";

    private final FileStorageService fileStorageService;
    private final FileRepository fileRepository;
    private final SubmissionFileRepository submissionFileRepository;
    private final SubmissionRepository submissionRepository;
    private final FileAttachmentPolicy attachmentPolicy;

    public SubmissionFileManagementService(
            FileStorageService fileStorageService,
            FileRepository fileRepository,
            SubmissionFileRepository submissionFileRepository,
            SubmissionRepository submissionRepository,
            FileAttachmentPolicy attachmentPolicy) {
        this.fileStorageService = fileStorageService;
        this.fileRepository = fileRepository;
        this.submissionFileRepository = submissionFileRepository;
        this.submissionRepository = submissionRepository;
        this.attachmentPolicy = attachmentPolicy;
    }

    /**
     * Stores and attaches one or more files to a delivery of the student.
     *
     * @param submissionId the delivery of the route
     * @param studentId the student of the session
     * @param files the files of the request, in order
     * @return the metadata of the attached files, in the same order
     * @throws ApiException a 404 for an unknown or foreign delivery, a 409 for a graded delivery and
     *         a 400 when a file breaks the attachment contract
     */
    @Transactional
    public List<FileMetadata> uploadFiles(Long submissionId, Long studentId, List<MultipartFile> files) {
        Submission submission = requireOwnedSubmission(submissionId, studentId);
        if (submission.getNota() != null) {
            throw new ApiException(HttpStatus.CONFLICT, SUBMISSION_ALREADY_GRADED, GRADED_MESSAGE);
        }

        int existingCount = submissionFileRepository.findFilesBySubmissionId(submissionId).size();
        // The whole batch is validated before the first byte is written: a rejected request never
        // leaves a stored file without its join row.
        attachmentPolicy.validate(files, existingCount);

        List<FileMetadata> stored = files.stream()
                .map(fileStorageService::storeFile)
                .toList();
        for (FileMetadata metadata : stored) {
            FileEntity file = fileRepository.getReferenceById(metadata.id());
            submissionFileRepository.save(new SubmissionFile(submission, file));
        }
        return stored;
    }

    /**
     * @param submissionId the delivery of the route
     * @param studentId the student of the session
     * @return the attachments of the delivery, only when the student of the session owns it
     * @throws ApiException a 404 for an unknown or foreign delivery
     */
    @Transactional(readOnly = true)
    public List<FileMetadata> getFilesForSubmission(Long submissionId, Long studentId) {
        requireOwnedSubmission(submissionId, studentId);
        return submissionFileRepository.findFilesBySubmissionId(submissionId).stream()
                .map(SubmissionFileManagementService::toMetadata)
                .toList();
    }

    /**
     * Removes one attachment of a delivery of the student. The join row is only removed when both
     * the delivery and the attachment belong to the student of the session.
     *
     * @param submissionId the delivery of the route
     * @param fileId the file of the route
     * @param studentId the student of the session
     * @throws ApiException a 404 for an unknown or foreign delivery or an attachment that is not
     *         part of it
     */
    @Transactional
    public void deleteSubmissionFile(Long submissionId, Long fileId, Long studentId) {
        requireOwnedSubmission(submissionId, studentId);

        SubmissionFileId id = new SubmissionFileId(submissionId, fileId);
        if (!submissionFileRepository.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                    ATTACHMENT_NOT_FOUND_MESSAGE);
        }
        submissionFileRepository.deleteById(id);
    }

    private Submission requireOwnedSubmission(Long submissionId, Long studentId) {
        return submissionRepository.findById(submissionId)
                .filter(submission -> studentId != null && submission.getStudent().getId().equals(studentId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        TeacherAssignmentGuard.RESOURCE_NOT_FOUND, SUBMISSION_NOT_FOUND_MESSAGE));
    }

    private static FileMetadata toMetadata(FileEntity file) {
        return new FileMetadata(file.getId(), file.getNombreOriginal(), file.getMimeType(),
                file.getTamanoBytes(), file.getCreadoEn());
    }
}
