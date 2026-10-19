package com.sigea.submissions;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Read access to {@code entregas_actividades}: the deliveries of the students for an activity. */
public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    /**
     * @param activityId the activity of the route
     * @return the deliveries of the activity with their student fetched, ordered by last name and
     *         then by first name
     */
    @Query("""
            SELECT s FROM Submission s JOIN FETCH s.student
            WHERE s.activity.id = :activityId
            ORDER BY s.student.apellidos, s.student.nombres
            """)
    List<Submission> findByActivityIdWithStudent(@Param("activityId") Long activityId);

}
