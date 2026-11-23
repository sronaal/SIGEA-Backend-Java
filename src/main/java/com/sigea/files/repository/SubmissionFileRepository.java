package com.sigea.files.repository;

import com.sigea.files.FileEntity;
import com.sigea.files.SubmissionFile;
import com.sigea.files.SubmissionFileId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface SubmissionFileRepository extends JpaRepository<SubmissionFile, SubmissionFileId> {

    @Query("SELECT sf.file FROM SubmissionFile sf WHERE sf.submission.id = :submissionId")
    List<FileEntity> findFilesBySubmissionId(@Param("submissionId") Long submissionId);

    /**
     * @param submissionIds the deliveries of a page of the teacher workspace
     * @return the attachments of those deliveries with their file fetched, in creation order
     */
    @Query("""
            SELECT sf FROM SubmissionFile sf
            JOIN FETCH sf.file
            WHERE sf.submission.id IN :submissionIds
            ORDER BY sf.file.creadoEn, sf.file.id
            """)
    List<SubmissionFile> findWithFileBySubmissionIds(@Param("submissionIds") Collection<Long> submissionIds);

    /**
     * Resolves every attachment of a file with the ownership chain {@code submission -> activity ->
     * assignment} fetched; the access resolver filters the rows by the actor of the session.
     *
     * @param fileId the file of the route
     * @return the attachments of that file, possibly more than one when a file is reused
     */
    @Query("""
            SELECT sf FROM SubmissionFile sf
            JOIN FETCH sf.submission s
            JOIN FETCH s.student
            JOIN FETCH s.activity a
            JOIN FETCH a.assignment
            WHERE sf.file.id = :fileId
            """)
    List<SubmissionFile> findWithOwnershipByFileId(@Param("fileId") Long fileId);
}
