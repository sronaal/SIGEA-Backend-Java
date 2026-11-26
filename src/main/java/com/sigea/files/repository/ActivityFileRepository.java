package com.sigea.files.repository;

import com.sigea.files.ActivityFile;
import com.sigea.files.ActivityFileId;
import com.sigea.files.FileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ActivityFileRepository extends JpaRepository<ActivityFile, ActivityFileId> {

    /**
     * @param activityId the activity that owns the material
     * @return the files attached to that activity, in creation order
     */
    @Query("""
            SELECT af.file FROM ActivityFile af
            WHERE af.activity.id = :activityId
            ORDER BY af.file.creadoEn, af.file.id
            """)
    List<FileEntity> findFilesByActivityId(@Param("activityId") Long activityId);

    /**
     * Resolves every material of a file with the ownership chain {@code activity -> assignment}
     * fetched; the access resolver filters the rows by the actor of the session.
     *
     * @param fileId the file of the route
     * @return the material rows of that file, possibly more than one when a file is reused
     */
    @Query("""
            SELECT af FROM ActivityFile af
            JOIN FETCH af.activity a
            JOIN FETCH a.assignment
            WHERE af.file.id = :fileId
            """)
    List<ActivityFile> findWithOwnershipByFileId(@Param("fileId") Long fileId);
}
