package com.sigea.submissions;

import org.springframework.data.jpa.repository.JpaRepository;

/** Read access to {@code entregas_actividades}: the deliveries of the students for an activity. */
public interface SubmissionRepository extends JpaRepository<Submission, Long> {
}
