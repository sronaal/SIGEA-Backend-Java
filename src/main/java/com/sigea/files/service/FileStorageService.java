package com.sigea.files.service;

import com.sigea.common.exception.ApiException;
import com.sigea.files.FileEntity;
import com.sigea.files.dto.FileMetadata;
import com.sigea.files.repository.FileRepository;
import com.sigea.teacherworkspace.service.TeacherAssignmentGuard;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Physical storage of the delivery attachments under {@code sigea.storage.location}. The client
 * filename is never used as a path: the stored name is a generated identifier plus a sanitized
 * suffix, and every resolved path must stay inside the root. A missing row or a missing file on
 * disk both answer 404, never 500.
 */
@Service
public class FileStorageService {

    private static final String FILE_NOT_FOUND_MESSAGE = "The file was not found.";
    private static final String DEFAULT_MIME_TYPE = "application/octet-stream";

    private final Path rootStoragePath;
    private final FileRepository fileRepository;

    public FileStorageService(
            @Value("${sigea.storage.location:uploads}") String storageLocation,
            FileRepository fileRepository) {
        this.rootStoragePath = Paths.get(storageLocation).toAbsolutePath().normalize();
        this.fileRepository = fileRepository;
        initStorageDirectory();
    }

    private void initStorageDirectory() {
        try {
            Files.createDirectories(rootStoragePath);
        } catch (IOException e) {
            throw new RuntimeException("Could not initialize storage directory", e);
        }
    }

    public FileMetadata storeFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Cannot store empty file.");
        }

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            // The client filename is never used as a path: strip any directory component and
            // replace unsafe characters before prefixing a generated identifier.
            String clientName = file.getOriginalFilename() == null ? "archivo" : file.getOriginalFilename();
            String safeName = Paths.get(clientName).getFileName().toString().replaceAll("[^A-Za-z0-9._-]", "_");
            String storedFileName = UUID.randomUUID().toString() + "_" + safeName;
            Path targetLocation = this.rootStoragePath.resolve(storedFileName).normalize();
            if (!targetLocation.startsWith(this.rootStoragePath)) {
                throw new IllegalArgumentException("Invalid file path.");
            }

            try (InputStream inputStream = file.getInputStream();
                 DigestInputStream digestInputStream = new DigestInputStream(inputStream, digest)) {
                Files.copy(digestInputStream, targetLocation, StandardCopyOption.REPLACE_EXISTING);
            }

            String hashSha256 = HexFormat.of().formatHex(digest.digest());
            String contentType = file.getContentType() == null || file.getContentType().isBlank()
                    ? DEFAULT_MIME_TYPE
                    : file.getContentType();

            FileEntity entity = new FileEntity(
                    clientName,
                    storedFileName,
                    contentType,
                    file.getSize(),
                    hashSha256,
                    storedFileName
            );

            FileEntity saved = fileRepository.save(entity);
            return new FileMetadata(saved.getId(), saved.getNombreOriginal(), saved.getMimeType(), saved.getTamanoBytes(), saved.getCreadoEn());

        } catch (IOException | NoSuchAlgorithmException ex) {
            throw new RuntimeException("Could not store file " + file.getOriginalFilename() + ". Please try again!", ex);
        }
    }

    /**
     * @param fileId the file of the route
     * @return the stored file ready to be streamed back
     * @throws ApiException a 404 when the metadata is unknown or the file is missing on disk
     */
    public StoredFile load(Long fileId) {
        FileEntity entity = requireEntity(fileId);
        Path path = rootStoragePath.resolve(entity.getRutaRelativa()).normalize();
        if (!path.startsWith(rootStoragePath) || !Files.isRegularFile(path)) {
            throw fileNotFound();
        }
        return new StoredFile(path, entity.getNombreOriginal(), entity.getMimeType(), entity.getTamanoBytes());
    }

    /**
     * @param fileId the file of the route
     * @return the stored metadata of the file
     * @throws ApiException a 404 when the metadata is unknown
     */
    public FileEntity requireEntity(Long fileId) {
        return fileRepository.findById(fileId).orElseThrow(FileStorageService::fileNotFound);
    }

    static ApiException fileNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                FILE_NOT_FOUND_MESSAGE);
    }
}
