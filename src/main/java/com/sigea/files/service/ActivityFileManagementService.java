package com.sigea.files.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.sigea.activities.Activity;
import com.sigea.activities.service.ActivityService;
import com.sigea.common.exception.ApiException;
import com.sigea.files.ActivityFile;
import com.sigea.files.ActivityFileId;
import com.sigea.files.FileEntity;
import com.sigea.files.dto.FileMetadata;
import com.sigea.files.repository.ActivityFileRepository;
import com.sigea.files.repository.FileRepository;
import com.sigea.academic.service.TeacherAssignmentGuard;

/**
 * Materials of an activity as seen by its professor. Every operation resolves the activity from
 * the route and checks that the assignment belongs to the professor of the session; a foreign or
 * unknown activity answers 404, never 403. The upload validates the whole batch before writing
 * anything, so a rejected request never leaves a stored file without its join row.
 */
@Service
public class ActivityFileManagementService {

    private static final String ATTACHMENT_NOT_FOUND_MESSAGE = "The attachment was not found.";

    private final FileStorageService fileStorageService;
    private final FileRepository fileRepository;
    private final ActivityFileRepository activityFileRepository;
    private final ActivityService activityService;
    private final FileAttachmentPolicy attachmentPolicy;

    public ActivityFileManagementService(
            FileStorageService fileStorageService,
            FileRepository fileRepository,
            ActivityFileRepository activityFileRepository,
            ActivityService activityService,
            FileAttachmentPolicy attachmentPolicy) {
        this.fileStorageService = fileStorageService;
        this.fileRepository = fileRepository;
        this.activityFileRepository = activityFileRepository;
        this.activityService = activityService;
        this.attachmentPolicy = attachmentPolicy;
    }

    /**
     * Stores and attaches one or more materials to an activity of the professor.
     *
     * @param activityId the activity of the route
     * @param professorId the professor of the session
     * @param files the files of the request, in order
     * @return the metadata of the attached files, in the same order
     * @throws ApiException a 404 for an unknown or foreign activity and a 400 when a file breaks
     *         the attachment contract
     */
    @Transactional
    public List<FileMetadata> uploadFiles(Long activityId, Long professorId, List<MultipartFile> files) {
        Activity activity = activityService.requireOwned(activityId, professorId);

        int existingCount = activityFileRepository.findFilesByActivityId(activityId).size();
        // The whole batch is validated before the first byte is written: a rejected request never
        // leaves a stored file without its join row.
        attachmentPolicy.validate(files, existingCount);

        List<FileMetadata> stored = files.stream()
                .map(fileStorageService::storeFile)
                .toList();
        for (FileMetadata metadata : stored) {
            FileEntity file = fileRepository.getReferenceById(metadata.id());
            activityFileRepository.save(new ActivityFile(activity, file));
        }
        return stored;
    }

    /**
     * @param activityId the activity of the route
     * @param professorId the professor of the session
     * @return the materials of the activity, only when the assignment belongs to the professor
     * @throws ApiException a 404 for an unknown or foreign activity
     */
    @Transactional(readOnly = true)
    public List<FileMetadata> getFilesForActivity(Long activityId, Long professorId) {
        activityService.requireOwned(activityId, professorId);
        return activityFileRepository.findFilesByActivityId(activityId).stream()
                .map(ActivityFileManagementService::toMetadata)
                .toList();
    }

    /**
     * Removes one material of an activity. The join row is only removed when both the activity and
     * the attachment belong to the professor of the session.
     *
     * @param activityId the activity of the route
     * @param fileId the file of the route
     * @param professorId the professor of the session
     * @throws ApiException a 404 for an unknown or foreign activity or an attachment that is not
     *         part of it
     */
    @Transactional
    public void deleteActivityFile(Long activityId, Long fileId, Long professorId) {
        activityService.requireOwned(activityId, professorId);

        ActivityFileId id = new ActivityFileId(activityId, fileId);
        if (!activityFileRepository.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                    ATTACHMENT_NOT_FOUND_MESSAGE);
        }
        activityFileRepository.deleteById(id);
    }

    private static FileMetadata toMetadata(FileEntity file) {
        return new FileMetadata(file.getId(), file.getNombreOriginal(), file.getMimeType(),
                file.getTamanoBytes(), file.getCreadoEn());
    }
}
